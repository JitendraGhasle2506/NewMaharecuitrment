package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxDeclaration;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.entity.TdsChallan;
import com.maharecruitment.gov.in.payroll.entity.TdsQuarterReturn;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxHistoryRepository;
import com.maharecruitment.gov.in.payroll.repository.TdsChallanRepository;
import com.maharecruitment.gov.in.payroll.repository.TdsQuarterReturnRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Form 16 for salary: Part A (tax deducted and deposited, by quarter and challan) and Part B (salary and tax
 * computation). Pay and TDS come from the approved and locked bills of the year; the deductor details, challans and
 * return receipt numbers are entered on the Form 16 screens because the payroll bills do not hold them.
 */
@Service
@Transactional(readOnly = true)
public class Form16Service {

    public static final String SETTING_NAME = "FORM16_DEDUCTOR_NAME";
    public static final String SETTING_ADDRESS = "FORM16_DEDUCTOR_ADDRESS";
    public static final String SETTING_TAN = "FORM16_DEDUCTOR_TAN";
    public static final String SETTING_PAN = "FORM16_DEDUCTOR_PAN";
    public static final String SETTING_SIGNATORY = "FORM16_SIGNATORY_NAME";
    public static final String SETTING_SIGNATORY_DESIGNATION = "FORM16_SIGNATORY_DESIGNATION";
    public static final String NOT_SET = "NOT SET";

    public record Deductor(String name, String address, String tan, String pan, String signatory, String designation) {
    }

    public record Person(Long employeeId, String code, String name, String pan, String address, String designation) {
    }

    public record AmountLine(String name, BigDecimal amount) {
    }

    public record QuarterRow(int quarter, String months, String receiptNumber, BigDecimal deducted, BigDecimal deposited) {
    }

    public record ChallanRow(String month, BigDecimal amount, String bsrCode, String challanSerial, LocalDate depositDate,
            boolean entered) {
    }

    public record PartA(List<QuarterRow> quarters, BigDecimal totalDeducted, BigDecimal totalDeposited,
            List<ChallanRow> challans) {
    }

    public record PartB(String regime, List<AmountLine> salaryLines, BigDecimal salaryFromEmployer,
            BigDecimal exemptAllowances, List<AmountLine> exemptLines, BigDecimal previousEmployerSalary,
            BigDecimal balanceSalary, BigDecimal otherIncome, BigDecimal deductions,
            IncomeTaxEngine.Result tax, BigDecimal tdsByEmployer, BigDecimal tdsByPreviousEmployer,
            BigDecimal balanceTax) {
    }

    public record Form16(String financialYear, String assessmentYear, LocalDate periodFrom, LocalDate periodTo,
            Deductor deductor, Person employee, boolean provisional, List<String> warnings, PartA partA, PartB partB) {
    }

    private final IncomeTaxHistoryRepository historyRepository;
    private final IncomeTaxService taxService;
    private final TdsChallanRepository challanRepository;
    private final TdsQuarterReturnRepository quarterRepository;
    private final PayrollSettingService settings;

    public Form16Service(IncomeTaxHistoryRepository historyRepository, IncomeTaxService taxService,
            TdsChallanRepository challanRepository, TdsQuarterReturnRepository quarterRepository,
            PayrollSettingService settings) {
        this.historyRepository = historyRepository;
        this.taxService = taxService;
        this.challanRepository = challanRepository;
        this.quarterRepository = quarterRepository;
        this.settings = settings;
    }

    public Deductor deductor() {
        return new Deductor(settings.get(SETTING_NAME, NOT_SET), settings.get(SETTING_ADDRESS, NOT_SET),
                settings.get(SETTING_TAN, NOT_SET), settings.get(SETTING_PAN, NOT_SET), settings.get(SETTING_SIGNATORY, NOT_SET),
                settings.get(SETTING_SIGNATORY_DESIGNATION, NOT_SET));
    }

    /** 1 for April to June up to 4 for January to March. */
    public static int quarterOf(int month) {
        return month >= 4 ? (month - 4) / 3 + 1 : 4;
    }

    public static String assessmentYearOf(String financialYear) {
        int start = IncomeTaxService.startYearOf(financialYear);
        return (start + 1) + "-" + String.format("%02d", (start + 2) % 100);
    }

    @Transactional(readOnly = true)
    public Form16 build(EmployeeEntity employee, String financialYear) {
        String fy = IncomeTaxService.requireFinancialYear(financialYear);
        int start = IncomeTaxService.startYearOf(fy);
        Long employeeId = employee.getEmployeeId();
        Set<String> exempt = taxService.exemptComponents();
        String tdsCode = taxService.tdsComponentCode();

        // pay and TDS of the final bills only
        List<Object[]> lines = historyRepository.findLinesWithStatus(employeeId, start, start + 1,
                List.of(RunStatus.APPROVED, RunStatus.LOCKED));
        Map<Long, YearMonth> monthOfLine = new HashMap<>();
        for (Object[] row : lines) {
            monthOfLine.put(((Number) row[0]).longValue(), YearMonth.of(((Number) row[1]).intValue(), ((Number) row[2]).intValue()));
        }
        Map<String, BigDecimal> salary = new LinkedHashMap<>();
        Map<String, BigDecimal> exemptPay = new LinkedHashMap<>();
        Map<YearMonth, BigDecimal> tdsByMonth = new TreeMap<>();
        if (!monthOfLine.isEmpty()) {
            for (Object[] row : historyRepository.findComponentsNamed(monthOfLine.keySet())) {
                String code = String.valueOf(row[1]).toUpperCase(Locale.ROOT);
                String name = String.valueOf(row[2]).replaceAll("\\s*arrears \\(.*\\)$", "");
                ComponentType type = (ComponentType) row[3];
                BigDecimal earned = row[4] == null ? BigDecimal.ZERO : (BigDecimal) row[4];
                if (type == ComponentType.EARNING) {
                    (exempt.contains(code) ? exemptPay : salary).merge(name, earned, BigDecimal::add);
                } else if (type == ComponentType.DEDUCTION && code.equals(tdsCode)) {
                    tdsByMonth.merge(monthOfLine.get(((Number) row[0]).longValue()), earned, BigDecimal::add);
                }
            }
        }

        // the declaration decides regime and the amounts from outside payroll
        Optional<EmployeeTaxDeclaration> declaration = taxService.declaration(employeeId, fy).filter(EmployeeTaxDeclaration::isInForce);
        String regime = declaration.map(EmployeeTaxDeclaration::getRegime).orElse(IncomeTaxService.NEW_REGIME);
        IncomeTaxEngine.Rules rules = taxService.rules(fy, regime).or(() -> taxService.rules(fy, IncomeTaxService.NEW_REGIME))
                .orElseThrow(() -> new IllegalStateException("No income tax rules are set up for " + fy
                        + ". Add them under Income Tax Configuration first."));
        BigDecimal previousSalary = declaration.map(EmployeeTaxDeclaration::getPreviousEmployerSalary).orElse(BigDecimal.ZERO);
        BigDecimal previousTds = declaration.map(EmployeeTaxDeclaration::getPreviousEmployerTds).orElse(BigDecimal.ZERO);
        BigDecimal other = declaration.map(EmployeeTaxDeclaration::getOtherIncome).orElse(BigDecimal.ZERO);
        BigDecimal deductions = declaration.map(EmployeeTaxDeclaration::getEligibleDeductions).orElse(BigDecimal.ZERO);
        boolean resident = declaration.map(EmployeeTaxDeclaration::isResident).orElse(true);

        BigDecimal salaryTotal = sum(salary.values());
        BigDecimal exemptTotal = sum(exemptPay.values());
        IncomeTaxEngine.Result tax = IncomeTaxEngine.calculate(rules,
                new IncomeTaxEngine.Income(salaryTotal, previousSalary, other, deductions, resident));
        BigDecimal tdsTotal = sum(tdsByMonth.values());
        PartB partB = new PartB(rules.regime(), amounts(salary), salaryTotal.add(exemptTotal), exemptTotal, amounts(exemptPay),
                previousSalary, salaryTotal.add(previousSalary), other, tax.deductions(), tax, tdsTotal, previousTds,
                tax.totalTax().subtract(tdsTotal).subtract(previousTds));

        PartA partA = partA(fy, tdsByMonth);
        EmployeeInfo info = new EmployeeInfo(employee);
        LocalDate fyStart = LocalDate.of(start, 4, 1);
        LocalDate fyEnd = LocalDate.of(start + 1, 3, 31);
        LocalDate from = employee.getJoiningDate() != null && employee.getJoiningDate().isAfter(fyStart) ? employee.getJoiningDate() : fyStart;
        LocalDate to = employee.getResignationDate() != null && employee.getResignationDate().isBefore(fyEnd) ? employee.getResignationDate() : fyEnd;

        long openLines = historyRepository.countLines(employeeId, start, start + 1,
                List.of(RunStatus.APPROVED, RunStatus.LOCKED, RunStatus.CANCELLED));
        boolean provisional = LocalDate.now().isBefore(fyEnd.plusDays(1)) || openLines > 0;
        Deductor deductor = deductor();
        List<String> warnings = new ArrayList<>();
        if (provisional) {
            warnings.add(LocalDate.now().isBefore(fyEnd.plusDays(1))
                    ? "The financial year has not ended: this Form 16 is provisional."
                    : "Some bills of this year are not approved or locked yet: this Form 16 is provisional.");
        }
        if (NOT_SET.equals(deductor.tan()) || NOT_SET.equals(deductor.pan()) || NOT_SET.equals(deductor.name())) {
            warnings.add("Deductor name, TAN or PAN is not set (Payroll settings FORM16_DEDUCTOR_*).");
        }
        if (info.pan() == null || info.pan().isBlank()) {
            warnings.add("The employee's PAN is missing.");
        }
        if (partA.challans().stream().anyMatch(c -> !c.entered())) {
            warnings.add("Challan details are missing for some months with TDS (TDS challans screen).");
        }
        if (partA.quarters().stream().anyMatch(q -> q.deducted().signum() > 0 && "-".equals(q.receiptNumber()))) {
            warnings.add("The return receipt number is missing for a quarter with TDS (TDS challans screen).");
        }
        if (monthOfLine.isEmpty()) {
            warnings.add("No approved or locked bill of this employee exists in " + fy + ".");
        }
        return new Form16(fy, assessmentYearOf(fy), from, to, deductor,
                new Person(employeeId, employee.getEmployeeCode(), employee.getFullName(), info.pan(), info.address(), info.designation()),
                provisional, warnings, partA, partB);
    }

    private PartA partA(String fy, Map<YearMonth, BigDecimal> tdsByMonth) {
        Map<YearMonth, TdsChallan> challans = new HashMap<>();
        for (TdsChallan challan : challanRepository.findByFinancialYearAndActiveTrueOrderByDeductionYearAscDeductionMonthAsc(fy)) {
            challans.put(YearMonth.of(challan.getDeductionYear(), challan.getDeductionMonth()), challan);
        }
        Map<Integer, String> receipts = new HashMap<>();
        for (TdsQuarterReturn row : quarterRepository.findByFinancialYearAndActiveTrueOrderByQuarterAsc(fy)) {
            receipts.put(row.getQuarter(), row.getReceiptNumber());
        }
        String[] monthsOfQuarter = { "Apr - Jun", "Jul - Sep", "Oct - Dec", "Jan - Mar" };
        BigDecimal[] deducted = { BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO };
        BigDecimal[] deposited = { BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO };
        List<ChallanRow> rows = new ArrayList<>();
        for (Map.Entry<YearMonth, BigDecimal> entry : tdsByMonth.entrySet()) {
            if (entry.getValue().signum() <= 0) {
                continue;
            }
            int q = quarterOf(entry.getKey().getMonthValue()) - 1;
            deducted[q] = deducted[q].add(entry.getValue());
            TdsChallan challan = challans.get(entry.getKey());
            if (challan != null) {
                deposited[q] = deposited[q].add(entry.getValue());
            }
            rows.add(new ChallanRow(entry.getKey().getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " "
                    + entry.getKey().getYear(), entry.getValue(), challan == null ? null : challan.getBsrCode(),
                    challan == null ? null : challan.getChallanSerial(), challan == null ? null : challan.getDepositDate(),
                    challan != null));
        }
        List<QuarterRow> quarters = new ArrayList<>();
        for (int q = 0; q < 4; q++) {
            quarters.add(new QuarterRow(q + 1, monthsOfQuarter[q], receipts.getOrDefault(q + 1, "-"), deducted[q], deposited[q]));
        }
        return new PartA(quarters, sum(List.of(deducted)), sum(List.of(deposited)), rows);
    }

    private static List<AmountLine> amounts(Map<String, BigDecimal> map) {
        List<AmountLine> lines = new ArrayList<>();
        map.forEach((name, amount) -> lines.add(new AmountLine(name, amount)));
        return lines;
    }

    private static BigDecimal sum(Iterable<BigDecimal> values) {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal value : values) {
            total = total.add(value);
        }
        return total;
    }

    /** The few employee fields the certificate prints. */
    private record EmployeeInfo(String pan, String address, String designation) {
        EmployeeInfo(EmployeeEntity employee) {
            this(employee.getPanNumber(), employee.getAddress(),
                    employee.getDesignation() == null ? null : employee.getDesignation().getDesignationName());
        }
    }

    /** Month names for the screens, in financial year order. */
    public static List<String> monthNames() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            names.add(Month.of((i + 3) % 12 + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH));
        }
        return names;
    }
}
