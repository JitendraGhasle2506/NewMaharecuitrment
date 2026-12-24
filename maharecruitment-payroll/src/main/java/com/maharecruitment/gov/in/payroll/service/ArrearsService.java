package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.ArrearsEntry;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.repository.ArrearsEntryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Arrears: money owed for earlier months of one component (Basic or any other). HR enters the period and the
 * monthly difference, the amount is calculated and kept with its working, and an approver releases it. An
 * Arrears bill then pays every approved entry of its employees exactly once.
 */
@Service
public class ArrearsService {

    private final ArrearsEntryRepository repository;
    private final PayComponentRepository componentRepository;
    private final PayrollRunEmployeeRepository runEmployeeRepository;
    /** Optional: without the income tax module an arrears bill carries no automatic TDS. */
    private IncomeTaxService incomeTaxService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setIncomeTaxService(IncomeTaxService incomeTaxService) {
        this.incomeTaxService = incomeTaxService;
    }

    public ArrearsService(ArrearsEntryRepository repository, PayComponentRepository componentRepository,
            PayrollRunEmployeeRepository runEmployeeRepository) {
        this.repository = repository;
        this.componentRepository = componentRepository;
        this.runEmployeeRepository = runEmployeeRepository;
    }

    @Transactional(readOnly = true)
    public List<ArrearsEntry> all() {
        return repository.findAllActive();
    }

    /**
     * Records arrears for earlier months.
     *
     * @param amountOverride when given it replaces months x difference (for example a part-month adjustment); the
     *                       working text still shows the standard calculation
     */
    @Transactional
    public ArrearsEntry create(Long employeeId, Long componentId, LocalDate periodFrom, LocalDate periodTo,
            BigDecimal monthlyDifference, BigDecimal amountOverride, String reason, String actor) {
        if (employeeId == null) {
            throw new IllegalArgumentException("Employee is required");
        }
        PayComponent component = componentRepository.findById(componentId == null ? -1L : componentId)
                .orElseThrow(() -> new IllegalArgumentException("Salary component is required"));
        if (periodFrom == null || periodTo == null) {
            throw new IllegalArgumentException("Arrears period (from and to month) is required");
        }
        LocalDate from = periodFrom.withDayOfMonth(1);
        LocalDate to = periodTo.withDayOfMonth(1);
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("Arrears 'to' month cannot be before the 'from' month");
        }
        if (monthlyDifference == null && amountOverride == null) {
            throw new IllegalArgumentException("Enter the monthly difference or the total amount");
        }
        int months = (int) java.time.temporal.ChronoUnit.MONTHS.between(from, to) + 1;
        BigDecimal difference = monthlyDifference == null ? BigDecimal.ZERO : monthlyDifference;
        BigDecimal calculated = difference.multiply(BigDecimal.valueOf(months)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = amountOverride == null ? calculated : amountOverride.setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Arrears amount must be more than zero");
        }
        ArrearsEntry entry = new ArrearsEntry();
        entry.setEmployeeId(employeeId);
        entry.setComponent(component);
        entry.setPeriodFrom(from);
        entry.setPeriodTo(to);
        entry.setMonths(months);
        entry.setMonthlyDifference(difference);
        entry.setAmount(amount);
        entry.setCalcDetails(months + " month(s) " + label(from) + " to " + label(to) + " x "
                + difference.toPlainString() + " = " + calculated.toPlainString()
                + (amountOverride == null ? "" : "; amount entered by HR: " + amount.toPlainString()));
        entry.setReason(reason == null || reason.isBlank() ? null : reason.trim());
        entry.setStatus(ArrearsEntry.PENDING);
        entry.setCreatedBy(actor);
        entry.setUpdatedBy(actor);
        return repository.save(entry);
    }

    @Transactional
    public ArrearsEntry approve(Long id, String actor) {
        ArrearsEntry entry = require(id);
        if (!ArrearsEntry.PENDING.equals(entry.getStatus())) {
            throw new IllegalStateException("Only pending arrears can be approved; this one is " + entry.getStatus());
        }
        entry.setStatus(ArrearsEntry.APPROVED);
        entry.setApprovedBy(actor);
        entry.setApprovedAt(LocalDateTime.now());
        entry.setUpdatedBy(actor);
        return repository.save(entry);
    }

    @Transactional
    public ArrearsEntry reject(Long id, String actor) {
        ArrearsEntry entry = require(id);
        if (entry.getPaidRunId() != null) {
            throw new IllegalStateException("These arrears are already part of a bill. Delete or cancel that bill first.");
        }
        entry.setStatus(ArrearsEntry.REJECTED);
        entry.setApprovedBy(actor);
        entry.setApprovedAt(LocalDateTime.now());
        entry.setUpdatedBy(actor);
        return repository.save(entry);
    }

    private ArrearsEntry require(Long id) {
        return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Arrears entry not found"));
    }

    /** Frees the arrears a bill had claimed (bill deleted, cancelled or regenerated). */
    @Transactional
    public void release(Long runId) {
        repository.release(runId);
    }

    /**
     * Fills an Arrears bill: one line per employee that has approved, unpaid arrears, one component line per entry.
     * Entries are claimed by the bill so that no later bill can pay them again.
     *
     * @return the number of employees on the bill
     */
    @Transactional
    public int populate(PayrollRun run, List<EmployeeEntity> employees, String actor) {
        List<Long> ids = employees.stream().map(EmployeeEntity::getEmployeeId).toList();
        List<ArrearsEntry> payable = ids.isEmpty() ? List.of() : repository.findPayable(ids);
        int count = 0;
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        for (EmployeeEntity employee : employees) {
            List<ArrearsEntry> mine = payable.stream().filter(a -> a.getEmployeeId().equals(employee.getEmployeeId())).toList();
            if (mine.isEmpty()) {
                continue;
            }
            PayrollRunEmployee line = new PayrollRunEmployee();
            line.setRun(run);
            line.setEmployeeId(employee.getEmployeeId());
            line.setEmployeeCode(employee.getEmployeeCode());
            line.setEmployeeName(employee.getFullName());
            line.setDesignation(employee.getDesignation() == null ? null : employee.getDesignation().getDesignationName());
            line.setStructureName("Arrears");
            line.setDaysInMonth(run.getDaysInMonth());
            BigDecimal lineGross = BigDecimal.ZERO;
            BigDecimal lineDeduction = BigDecimal.ZERO;
            List<String> notes = new ArrayList<>();
            for (ArrearsEntry entry : mine) {
                PayrollRunComponent component = new PayrollRunComponent();
                component.setRunEmployee(line);
                component.setComponentId(entry.getComponent().getId());
                component.setCode(entry.getComponent().getCode().toUpperCase(Locale.ROOT));
                component.setName(entry.getComponent().getName() + " arrears (" + label(entry.getPeriodFrom()) + " - "
                        + label(entry.getPeriodTo()) + ")");
                component.setType(entry.getComponent().getType());
                component.setDisplayOrder(entry.getComponent().getDisplayOrder());
                component.setShowOnPayslip(true);
                component.setFullAmount(entry.getAmount());
                component.setEarnedAmount(entry.getAmount());
                component.setRuleSnapshot(truncate("ARREARS #" + entry.getId() + ": " + entry.getCalcDetails(), 590));
                line.getComponents().add(component);
                if (entry.getComponent().getType() == ComponentType.EARNING) {
                    lineGross = lineGross.add(entry.getAmount());
                } else if (entry.getComponent().getType() == ComponentType.DEDUCTION) {
                    lineDeduction = lineDeduction.add(entry.getAmount());
                }
                entry.setPaidRunId(run.getId());
                notes.add(entry.getComponent().getCode() + " " + label(entry.getPeriodFrom()) + "-" + label(entry.getPeriodTo()));
            }
            if (incomeTaxService != null) {
                // arrears are taxed in the month they are paid: the extra annual tax they cause
                List<String> taxNotes = new ArrayList<>();
                lineDeduction = lineDeduction.add(incomeTaxService.applyToLine(line, employee.getEmployeeId(),
                        employee.getResignationDate(), YearMonth.of(run.getYear(), run.getMonth()), run.getBillType(),
                        run.getId(), null, lineGross, lineDeduction, taxNotes, actor));
                notes.addAll(taxNotes);
            }
            line.setGrossFull(lineGross);
            line.setGrossEarned(lineGross);
            line.setTotalDeduction(lineDeduction);
            line.setNetPayable(lineGross.subtract(lineDeduction));
            line.setMessage(truncate("Arrears: " + String.join("; ", notes), 990));
            if (line.getNetPayable().signum() < 0) {
                line.setLineStatus("ERROR");
                line.setMessage(truncate("Net payable is negative; " + line.getMessage(), 990));
            } else {
                gross = gross.add(lineGross);
                net = net.add(line.getNetPayable());
            }
            runEmployeeRepository.save(line);
            count++;
            if ("ERROR".equals(line.getLineStatus())) {
                run.setErrorCount(run.getErrorCount() + 1);
            }
        }
        repository.saveAll(payable);
        if (count == 0) {
            throw new IllegalStateException("No approved, unpaid arrears exist for the employees of this bill group. "
                    + "Enter arrears and get them approved first.");
        }
        run.setEmployeeCount(count);
        run.setTotalGross(gross);
        run.setTotalNet(net);
        return count;
    }

    static String label(LocalDate month) {
        return Month.of(month.getMonthValue()).getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + month.getYear();
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    /** First day of a month given as year and month, convenient for forms that post "yyyy-MM". */
    public static LocalDate monthStart(String yearMonth) {
        return YearMonth.parse(yearMonth).atDay(1);
    }
}
