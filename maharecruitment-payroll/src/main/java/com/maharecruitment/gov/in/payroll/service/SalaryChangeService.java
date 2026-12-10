package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Month-over-month salary change statement. It only reads payroll results: components of the previous and the
 * current month are compared by component master id, a component missing in one month counts as zero, and bills that
 * were deleted or cancelled never count. Nothing here changes any payroll calculation.
 */
@Service
public class SalaryChangeService {

    public static final String INCREASED = "INCREASED";
    public static final String DECREASED = "DECREASED";
    public static final String NEW = "NEW";
    public static final String REMOVED = "REMOVED";
    public static final String UNCHANGED = "UNCHANGED";

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");

    private final PayrollRunEmployeeRepository runEmployeeRepository;
    private final PayrollEmployeeRepository employeeRepository;
    private final PayComponentRepository componentRepository;
    private final EmployeeSalaryRepository salaryRepository;
    private final EmployeeComponentRepository employeeComponentRepository;

    public SalaryChangeService(PayrollRunEmployeeRepository runEmployeeRepository,
            PayrollEmployeeRepository employeeRepository, PayComponentRepository componentRepository,
            EmployeeSalaryRepository salaryRepository, EmployeeComponentRepository employeeComponentRepository) {
        this.runEmployeeRepository = runEmployeeRepository;
        this.employeeRepository = employeeRepository;
        this.componentRepository = componentRepository;
        this.salaryRepository = salaryRepository;
        this.employeeComponentRepository = employeeComponentRepository;
    }

    public record ComponentChange(Long componentId, String code, String name, ComponentType type, BigDecimal previous,
            BigDecimal current, BigDecimal difference, String change) {
    }

    public record EmployeeChange(Long employeeId, String employeeCode, String employeeName, String department,
            String designation, List<ComponentChange> rows, BigDecimal previousEarnings, BigDecimal currentEarnings,
            BigDecimal earningsDifference, BigDecimal previousNet, BigDecimal currentNet, BigDecimal netDifference,
            BigDecimal percentChange, String reason, String updatedBy, LocalDateTime updatedAt, boolean changed,
            boolean inPrevious, boolean inCurrent) {
    }

    public record Statement(int year, int month, int previousYear, int previousMonth, String currentLabel,
            String previousLabel, boolean currentAvailable, boolean previousAvailable, String message,
            List<EmployeeChange> employees, int changedCount) {
    }

    /** One employee's month: component amounts by master id, plus totals and paid days. */
    private static final class MonthFigures {
        final Map<String, ComponentChange> byKey = new LinkedHashMap<>();
        final Map<String, BigDecimal> amounts = new LinkedHashMap<>();
        final Map<String, PayrollRunComponent> meta = new LinkedHashMap<>();
        BigDecimal net = BigDecimal.ZERO;
        BigDecimal paidDays = BigDecimal.ZERO;
        int daysInMonth;
        String code;
        String name;
        String designation;
    }

    @Transactional(readOnly = true)
    public Statement compare(int year, int month, boolean changesOnly) {
        YearMonth current = YearMonth.of(year, month);
        YearMonth previous = current.minusMonths(1);
        Map<String, Long> idsByCode = new HashMap<>();
        Map<Long, PayComponent> components = new HashMap<>();
        for (PayComponent component : componentRepository.findAll()) {
            idsByCode.put(component.getCode().toUpperCase(Locale.ROOT), component.getId());
            components.put(component.getId(), component);
        }
        Map<Long, MonthFigures> now = load(current, idsByCode);
        Map<Long, MonthFigures> before = load(previous, idsByCode);
        String currentLabel = label(current);
        String previousLabel = label(previous);
        if (now.isEmpty()) {
            return new Statement(year, month, previous.getYear(), previous.getMonthValue(), currentLabel, previousLabel,
                    false, !before.isEmpty(), "No payroll is available for " + currentLabel
                            + " (no generated bill, or every bill was deleted or cancelled). Generate the bill first.",
                    List.of(), 0);
        }
        if (before.isEmpty()) {
            return new Statement(year, month, previous.getYear(), previous.getMonthValue(), currentLabel, previousLabel,
                    true, false, "Comparison data is not available: there is no payroll for the previous month, "
                            + previousLabel + ", or it was deleted or cancelled.",
                    List.of(), 0);
        }

        java.util.Set<Long> ids = new java.util.LinkedHashSet<>(now.keySet());
        ids.addAll(before.keySet());
        Map<Long, EmployeeEntity> people = new HashMap<>();
        employeeRepository.findAllById(ids).forEach(e -> people.put(e.getEmployeeId(), e));
        Map<Long, List<String>> reasons = new HashMap<>();
        Map<Long, String> updatedBy = new HashMap<>();
        Map<Long, LocalDateTime> updatedAt = new HashMap<>();
        collectReasons(ids, current, reasons, updatedBy, updatedAt);

        List<EmployeeChange> result = new ArrayList<>();
        int changedCount = 0;
        for (Long employeeId : ids) {
            MonthFigures cur = now.get(employeeId);
            MonthFigures prev = before.get(employeeId);
            Map<String, ComponentType> types = new LinkedHashMap<>();
            Map<String, String> names = new LinkedHashMap<>();
            for (MonthFigures figures : java.util.Arrays.asList(prev, cur)) {
                if (figures == null) {
                    continue;
                }
                figures.meta.forEach((key, c) -> {
                    types.putIfAbsent(key, c.getType());
                    names.putIfAbsent(key, c.getName());
                });
            }
            List<ComponentChange> rows = new ArrayList<>();
            BigDecimal prevEarnings = BigDecimal.ZERO;
            BigDecimal curEarnings = BigDecimal.ZERO;
            boolean changed = prev == null || cur == null;
            for (String key : types.keySet()) {
                BigDecimal p = prev == null ? BigDecimal.ZERO : prev.amounts.getOrDefault(key, BigDecimal.ZERO);
                BigDecimal c = cur == null ? BigDecimal.ZERO : cur.amounts.getOrDefault(key, BigDecimal.ZERO);
                boolean hadBefore = prev != null && prev.amounts.containsKey(key) && p.signum() != 0;
                boolean hasNow = cur != null && cur.amounts.containsKey(key) && c.signum() != 0;
                if (!hadBefore && !hasNow) {
                    continue; // zero in both months: nothing to show
                }
                BigDecimal diff = c.subtract(p);
                String change = !hadBefore ? NEW : !hasNow ? REMOVED
                        : diff.signum() > 0 ? INCREASED : diff.signum() < 0 ? DECREASED : UNCHANGED;
                if (!UNCHANGED.equals(change)) {
                    changed = true;
                }
                Long componentId = key.startsWith("#") ? Long.valueOf(key.substring(1)) : null;
                PayComponent master = componentId == null ? null : components.get(componentId);
                rows.add(new ComponentChange(componentId, master == null ? key : master.getCode(),
                        master == null ? names.get(key) : master.getName(), types.get(key), p, c, diff, change));
                if (types.get(key) == ComponentType.EARNING) {
                    prevEarnings = prevEarnings.add(p);
                    curEarnings = curEarnings.add(c);
                }
            }
            rows.sort(Comparator.comparing((ComponentChange r) -> r.type().ordinal()).thenComparing(ComponentChange::name));
            BigDecimal prevNet = prev == null ? BigDecimal.ZERO : prev.net;
            BigDecimal curNet = cur == null ? BigDecimal.ZERO : cur.net;
            BigDecimal netDiff = curNet.subtract(prevNet);
            if (netDiff.signum() != 0) {
                changed = true;
            }
            BigDecimal percent = prevNet.signum() == 0 ? null
                    : netDiff.multiply(BigDecimal.valueOf(100)).divide(prevNet, 2, RoundingMode.HALF_UP);

            List<String> why = new ArrayList<>(reasons.getOrDefault(employeeId, List.of()));
            if (prev == null) {
                why.add("Not paid in " + previousLabel);
            }
            if (cur == null) {
                why.add("Not paid in " + currentLabel);
            }
            if (prev != null && cur != null && prev.paidDays.compareTo(cur.paidDays) != 0) {
                why.add("Paid days " + prev.paidDays.stripTrailingZeros().toPlainString() + " to "
                        + cur.paidDays.stripTrailingZeros().toPlainString());
            }
            if (prev != null && cur != null && prev.daysInMonth != cur.daysInMonth) {
                why.add("Days in month " + prev.daysInMonth + " to " + cur.daysInMonth + " (pay is prorated by days)");
            }
            EmployeeEntity person = people.get(employeeId);
            MonthFigures source = cur != null ? cur : prev;
            if (changed) {
                changedCount++;
            }
            if (changesOnly && !changed) {
                continue;
            }
            result.add(new EmployeeChange(employeeId,
                    person != null && person.getEmployeeCode() != null ? person.getEmployeeCode() : source.code,
                    person != null ? person.getFullName() : source.name,
                    person != null && person.getDepartment() != null ? person.getDepartment().getDepartmentName() : "-",
                    person != null && person.getDesignation() != null ? person.getDesignation().getDesignationName()
                            : source.designation,
                    rows, prevEarnings, curEarnings, curEarnings.subtract(prevEarnings), prevNet, curNet, netDiff,
                    percent, why.isEmpty() ? null : String.join("; ", why), updatedBy.get(employeeId),
                    updatedAt.get(employeeId), changed, prev != null, cur != null));
        }
        result.sort(Comparator.comparing(EmployeeChange::employeeName, Comparator.nullsLast(String::compareToIgnoreCase)));
        return new Statement(year, month, previous.getYear(), previous.getMonthValue(), currentLabel, previousLabel,
                true, true, null, result, changedCount);
    }

    /**
     * Figures of the live regular and supplementary bills of a month, summed per employee. Arrears bills are not part
     * of the salary of the month, and cancelled bills never count.
     */
    private Map<Long, MonthFigures> load(YearMonth period, Map<String, Long> idsByCode) {
        Map<Long, MonthFigures> result = new LinkedHashMap<>();
        for (PayrollRunEmployee line : runEmployeeRepository.findForPeriod(period.getYear(), period.getMonthValue(),
                RunStatus.CANCELLED, BillType.ARREARS)) {
            MonthFigures figures = result.computeIfAbsent(line.getEmployeeId(), id -> new MonthFigures());
            figures.code = line.getEmployeeCode();
            figures.name = line.getEmployeeName();
            figures.designation = line.getDesignation();
            figures.net = figures.net.add(line.getNetPayable());
            figures.paidDays = figures.paidDays.add(line.getPaidDays());
            figures.daysInMonth = line.getDaysInMonth();
            for (PayrollRunComponent component : line.getComponents()) {
                Long id = component.getComponentId() != null ? component.getComponentId()
                        : idsByCode.get(component.getCode() == null ? "" : component.getCode().toUpperCase(Locale.ROOT));
                // identity is the component master id; a code that has no master falls back to the code itself
                String key = id != null ? "#" + id : component.getCode();
                figures.amounts.merge(key, component.getEarnedAmount(), BigDecimal::add);
                figures.meta.putIfAbsent(key, component);
            }
        }
        return result;
    }

    private void collectReasons(java.util.Set<Long> ids, YearMonth current, Map<Long, List<String>> reasons,
            Map<Long, String> updatedBy, Map<Long, LocalDateTime> updatedAt) {
        List<EmployeeSalary> salaries = salaryRepository.findByEmployeeIdInAndEffectiveFromBetweenAndActiveTrue(ids,
                current.atDay(1), current.atEndOfMonth());
        for (EmployeeSalary salary : salaries) {
            reasons.computeIfAbsent(salary.getEmployeeId(), k -> new ArrayList<>())
                    .add("Salary revised effective " + salary.getEffectiveFrom().format(DATE));
            touch(salary.getEmployeeId(), salary.getUpdatedBy(), salary.getUpdatedDate(), updatedBy, updatedAt);
        }
        List<EmployeeComponent> extras = employeeComponentRepository.findByEmployeeIdInAndEffectiveFromBetweenAndActiveTrue(
                ids, current.atDay(1), current.atEndOfMonth());
        for (EmployeeComponent extra : extras) {
            String note = extra.getComponent().getName() + " changed effective " + extra.getEffectiveFrom().format(DATE)
                    + (extra.getRemarks() == null || extra.getRemarks().isBlank() ? "" : " (" + extra.getRemarks() + ")");
            reasons.computeIfAbsent(extra.getEmployeeId(), k -> new ArrayList<>()).add(note);
            touch(extra.getEmployeeId(), extra.getUpdatedBy(), extra.getUpdatedDate(), updatedBy, updatedAt);
        }
    }

    private static void touch(Long employeeId, String by, LocalDateTime at, Map<Long, String> updatedBy,
            Map<Long, LocalDateTime> updatedAt) {
        LocalDateTime known = updatedAt.get(employeeId);
        if (at != null && (known == null || at.isAfter(known))) {
            updatedAt.put(employeeId, at);
            updatedBy.put(employeeId, by);
        }
    }

    public static String label(YearMonth period) {
        return Month.of(period.getMonthValue()).getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + period.getYear();
    }
}
