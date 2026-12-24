package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Declared;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Plan;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Projection;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Rules;
import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxCalculation;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxDeclaration;
import com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.repository.EmployeeTaxCalculationRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeTaxDeclarationRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxHistoryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxSlabRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxSurchargeRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxYearRepository;

/**
 * Income tax for payroll: loads the rules of the year from the database, works out what the year looks like for an
 * employee (paid so far, this bill, months still to come) and asks {@link IncomeTaxEngine} for the TDS of the bill.
 */
@Service
@Transactional
public class IncomeTaxService {

    /** Payroll settings (Payroll > Masters > Settings). */
    public static final String SETTING_AUTO_DEDUCT = "TDS_AUTO_DEDUCT";
    public static final String SETTING_COMPONENT = "TDS_COMPONENT_CODE";
    public static final String SETTING_EXEMPT = "TAX_EXEMPT_COMPONENTS";
    public static final String DEFAULT_COMPONENT = "TDS";
    public static final String NEW_REGIME = "NEW";
    public static final String OLD_REGIME = "OLD";

    private final IncomeTaxYearRepository yearRepository;
    private final IncomeTaxSlabRepository slabRepository;
    private final IncomeTaxSurchargeRepository surchargeRepository;
    private final EmployeeTaxDeclarationRepository declarationRepository;
    private final EmployeeTaxCalculationRepository calculationRepository;
    private final IncomeTaxHistoryRepository historyRepository;
    private final PayrollSettingService settings;
    private final PayComponentRepository componentRepository;

    public IncomeTaxService(IncomeTaxYearRepository yearRepository, IncomeTaxSlabRepository slabRepository,
            IncomeTaxSurchargeRepository surchargeRepository, EmployeeTaxDeclarationRepository declarationRepository,
            EmployeeTaxCalculationRepository calculationRepository, IncomeTaxHistoryRepository historyRepository,
            PayrollSettingService settings, PayComponentRepository componentRepository) {
        this.yearRepository = yearRepository;
        this.slabRepository = slabRepository;
        this.surchargeRepository = surchargeRepository;
        this.declarationRepository = declarationRepository;
        this.calculationRepository = calculationRepository;
        this.historyRepository = historyRepository;
        this.settings = settings;
        this.componentRepository = componentRepository;
    }

    // ------------------------------------------------------------------ settings

    public boolean autoDeductEnabled() {
        return settings.isYes(SETTING_AUTO_DEDUCT, true);
    }

    public String tdsComponentCode() {
        return settings.get(SETTING_COMPONENT, DEFAULT_COMPONENT).trim().toUpperCase(Locale.ROOT);
    }

    /** Components that are not taxable salary (for example a reimbursement), by code. */
    public Set<String> exemptComponents() {
        String value = settings.get(SETTING_EXEMPT, "");
        return java.util.Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty() && !"NONE".equalsIgnoreCase(s))
                .map(s -> s.toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
    }

    /** Pay of a bill line that is taxable: earnings less the exempt components. */
    public BigDecimal taxableOf(BigDecimal gross, Iterable<PayrollRunComponent> components, boolean full) {
        Set<String> exempt = exemptComponents();
        BigDecimal taxable = gross == null ? BigDecimal.ZERO : gross;
        for (PayrollRunComponent component : components) {
            if (component.getType() == ComponentType.EARNING && exempt.contains(component.getCode().toUpperCase(Locale.ROOT))) {
                taxable = taxable.subtract(full ? component.getFullAmount() : component.getEarnedAmount());
            }
        }
        return taxable.max(BigDecimal.ZERO);
    }

    // ------------------------------------------------------------------ financial year

    /** The financial year (April to March) a month belongs to, as 2026-27. */
    public static String financialYearOf(YearMonth month) {
        int start = month.getMonthValue() >= 4 ? month.getYear() : month.getYear() - 1;
        return start + "-" + String.format("%02d", (start + 1) % 100);
    }

    public static int startYearOf(String financialYear) {
        try {
            return Integer.parseInt(financialYear.substring(0, 4));
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException("Financial year must look like 2026-27");
        }
    }

    /** Validates a financial year such as 2026-27 (the second part must be the following year). */
    public static String requireFinancialYear(String value) {
        if (value == null || !value.matches("\\d{4}-\\d{2}")) {
            throw new IllegalArgumentException("Financial year must look like 2026-27");
        }
        int start = Integer.parseInt(value.substring(0, 4));
        if ((start + 1) % 100 != Integer.parseInt(value.substring(5))) {
            throw new IllegalArgumentException("Financial year " + value + " is not consecutive; did you mean "
                    + start + "-" + String.format("%02d", (start + 1) % 100) + "?");
        }
        return value;
    }

    // ------------------------------------------------------------------ rules and declaration

    @Transactional(readOnly = true)
    public Optional<Rules> rules(String financialYear, String regime) {
        return yearRepository.findFirstByFinancialYearAndRegimeAndActiveTrue(financialYear, regime).map(this::toRules);
    }

    public Rules toRules(IncomeTaxYear year) {
        List<IncomeTaxEngine.SlabRule> slabs = slabRepository.findByFinancialYearIdAndActiveTrueOrderByMinIncomeAsc(year.getId())
                .stream().map(s -> new IncomeTaxEngine.SlabRule(s.getMinIncome(), s.getMaxIncome(), s.getTaxPercent())).toList();
        List<IncomeTaxEngine.SurchargeRule> surcharges = surchargeRepository
                .findByFinancialYearIdAndActiveTrueOrderByThresholdIncomeAsc(year.getId()).stream()
                .map(s -> new IncomeTaxEngine.SurchargeRule(s.getThresholdIncome(), s.getSurchargePercent())).toList();
        return new Rules(year.getFinancialYear(), year.getRegime(), year.getStandardDeduction(), year.getRebateLimit(),
                year.getMaxRebate(), year.getCessPercent(), year.isDeductionsAllowed(), year.getRoundingUnit(), slabs, surcharges);
    }

    @Transactional(readOnly = true)
    public Optional<EmployeeTaxDeclaration> declaration(Long employeeId, String financialYear) {
        return declarationRepository.findFirstByEmployeeIdAndFinancialYearAndActiveTrue(employeeId, financialYear);
    }

    private static Declared declared(Optional<EmployeeTaxDeclaration> declaration) {
        return declaration.filter(EmployeeTaxDeclaration::isInForce)
                .map(d -> new Declared(d.getPreviousEmployerSalary(), d.getPreviousEmployerTds(), d.getOtherIncome(),
                        d.getEligibleDeductions(), d.isResident()))
                .orElse(new Declared(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, true));
    }

    // ------------------------------------------------------------------ what earlier bills paid

    /** Taxable pay and TDS of the other live bills of the year, and the months already billed regularly. */
    /** {@code lastRegularTaxable} is the pay of the latest regular bill, used to project months to come on one-off bills. */
    public record Paid(BigDecimal taxable, BigDecimal tds, Set<YearMonth> regularMonths, BigDecimal lastRegularTaxable) {
    }

    @Transactional(readOnly = true)
    public Paid paidInYear(Long employeeId, String financialYear, Long excludeRunId, YearMonth before) {
        int start = startYearOf(financialYear);
        List<Object[]> lines = historyRepository.findLines(employeeId, start, start + 1,
                excludeRunId == null ? -1L : excludeRunId, RunStatus.CANCELLED);
        Map<Long, Object[]> kept = new HashMap<>();
        for (Object[] line : lines) {
            YearMonth month = YearMonth.of(((Number) line[2]).intValue(), ((Number) line[3]).intValue());
            if (before == null || month.isBefore(before)) {
                kept.put(((Number) line[0]).longValue(), line);
            }
        }
        Set<String> exempt = exemptComponents();
        String tdsCode = tdsComponentCode();
        Map<Long, BigDecimal> exemptByLine = new HashMap<>();
        BigDecimal tds = BigDecimal.ZERO;
        if (!kept.isEmpty()) {
            for (Object[] row : historyRepository.findComponents(kept.keySet())) {
                String code = String.valueOf(row[1]).toUpperCase(Locale.ROOT);
                ComponentType type = (ComponentType) row[2];
                BigDecimal earned = row[3] == null ? BigDecimal.ZERO : (BigDecimal) row[3];
                if (type == ComponentType.EARNING && exempt.contains(code)) {
                    exemptByLine.merge(((Number) row[0]).longValue(), earned, BigDecimal::add);
                } else if (type == ComponentType.DEDUCTION && code.equals(tdsCode)) {
                    tds = tds.add(earned);
                }
            }
        }
        BigDecimal taxable = BigDecimal.ZERO;
        Set<YearMonth> regular = new HashSet<>();
        YearMonth latestRegular = null;
        BigDecimal latestRegularTaxable = BigDecimal.ZERO;
        for (Map.Entry<Long, Object[]> entry : kept.entrySet()) {
            Object[] line = entry.getValue();
            BigDecimal gross = line[5] == null ? BigDecimal.ZERO : (BigDecimal) line[5];
            BigDecimal pay = gross.subtract(exemptByLine.getOrDefault(entry.getKey(), BigDecimal.ZERO)).max(BigDecimal.ZERO);
            taxable = taxable.add(pay);
            if (line[4] == BillType.REGULAR) {
                YearMonth month = YearMonth.of(((Number) line[2]).intValue(), ((Number) line[3]).intValue());
                regular.add(month);
                if (latestRegular == null || month.isAfter(latestRegular)) {
                    latestRegular = month;
                    latestRegularTaxable = pay;
                }
            }
        }
        return new Paid(taxable, tds, regular, latestRegularTaxable);
    }

    /** Regular months after {@code month} up to March (or the month of leaving) that no bill covers yet. */
    static int monthsToCome(YearMonth month, String financialYear, Set<YearMonth> alreadyBilled, LocalDate leftOn) {
        YearMonth last = YearMonth.of(startYearOf(financialYear) + 1, 3);
        if (leftOn != null && YearMonth.from(leftOn).isBefore(last)) {
            last = YearMonth.from(leftOn);
        }
        int count = 0;
        for (YearMonth m = month.plusMonths(1); !m.isAfter(last); m = m.plusMonths(1)) {
            if (!alreadyBilled.contains(m)) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ the decision

    /** The outcome for one bill line or one screen calculation. */
    public record Decision(String financialYear, String regime, Declared declared, Plan plan, BigDecimal tds,
            String note) {
    }

    /**
     * @param excludeRunId   the bill being generated (its earlier draft is ignored); null from the screen
     * @param thisBillTaxable taxable pay of the bill
     * @param monthlyTaxable the regular monthly taxable pay, projected over the months to come
     * @param asOfProjection from the screen: bills of this month and later are ignored and the month is projected
     * @param netBeforeTds   TDS never exceeds this, so net pay cannot go negative; null for no cap
     */
    @Transactional(readOnly = true)
    public Optional<Decision> decide(Long employeeId, LocalDate leftOn, YearMonth month, BillType billType,
            Long excludeRunId, BigDecimal thisBillTaxable, BigDecimal monthlyTaxable, boolean asOfProjection,
            BigDecimal netBeforeTds) {
        String fy = financialYearOf(month);
        Optional<EmployeeTaxDeclaration> declaration = declaration(employeeId, fy);
        String regime = declaration.filter(EmployeeTaxDeclaration::isInForce).map(EmployeeTaxDeclaration::getRegime)
                .orElse(NEW_REGIME);
        String note = null;
        Optional<Rules> rules = rules(fy, regime);
        if (rules.isEmpty() && !NEW_REGIME.equals(regime)) {
            rules = rules(fy, NEW_REGIME);
            note = regime + " regime is not configured for " + fy + "; new regime used";
            regime = NEW_REGIME;
        }
        if (rules.isEmpty()) {
            return Optional.empty();
        }
        Paid paid = paidInYear(employeeId, fy, excludeRunId, asOfProjection ? month : null);
        int future = monthsToCome(month, fy, asOfProjection ? Set.of() : paid.regularMonths(), leftOn);
        Declared declared = declared(declaration);
        BigDecimal monthly = monthlyTaxable != null ? monthlyTaxable : paid.lastRegularTaxable();
        Projection projection = new Projection(paid.taxable(), paid.tds(), thisBillTaxable, monthly, future,
                billType == BillType.REGULAR);
        Plan plan = IncomeTaxEngine.plan(rules.get(), declared, projection);
        BigDecimal tds = plan.tds();
        if (netBeforeTds != null && tds.compareTo(netBeforeTds.max(BigDecimal.ZERO)) > 0) {
            tds = netBeforeTds.max(BigDecimal.ZERO);
            note = "TDS limited to the pay available; the rest is recovered in later months";
        }
        return Optional.of(new Decision(fy, regime, declared, plan, tds, note));
    }

    // ------------------------------------------------------------------ a bill line

    /**
     * Adds the TDS deduction to a bill line and records the calculation in the employee's history. Called while a
     * bill is generated, so approved and locked bills (which cannot be generated again) are never touched.
     *
     * @param grossFull       full month taxable pay source (the bill's gross before loss of pay); null for one-off bills
     * @param otherDeductions deductions of the line before TDS, so net pay cannot go negative
     * @return the TDS added, zero when none applies
     */
    public BigDecimal applyToLine(PayrollRunEmployee line, Long employeeId, LocalDate leftOn, YearMonth month,
            BillType billType, Long runId, BigDecimal grossFull, BigDecimal grossEarned, BigDecimal otherDeductions,
            List<String> messages, String actor) {
        if (!autoDeductEnabled()) {
            return BigDecimal.ZERO;
        }
        String code = tdsComponentCode();
        if (line.getComponents().stream().anyMatch(c -> code.equalsIgnoreCase(c.getCode()))) {
            messages.add("TDS is already a component of this salary; the Income Tax module did not add it again");
            return BigDecimal.ZERO;
        }
        PayComponent component = componentRepository.findAll().stream()
                .filter(c -> c.isActive() && code.equalsIgnoreCase(c.getCode()) && c.getType() == ComponentType.DEDUCTION)
                .findFirst().orElse(null);
        if (component == null) {
            messages.add("Income tax not deducted: there is no active deduction component with code " + code);
            return BigDecimal.ZERO;
        }
        BigDecimal taxableEarned = taxableOf(grossEarned, line.getComponents(), false);
        BigDecimal taxableFull = grossFull == null ? null : taxableOf(grossFull, line.getComponents(), true);
        Optional<Decision> decision = decide(employeeId, leftOn, month, billType, runId, taxableEarned, taxableFull, false,
                grossEarned.subtract(otherDeductions));
        if (decision.isEmpty()) {
            return BigDecimal.ZERO; // no rules for this financial year: nothing to deduct
        }
        Decision d = decision.get();
        record(employeeId, month, runId, EmployeeTaxCalculation.SOURCE_RUN, d, actor);
        if (d.note() != null) {
            messages.add(d.note());
        }
        if (d.tds().signum() <= 0) {
            return BigDecimal.ZERO;
        }
        PayrollRunComponent row = new PayrollRunComponent();
        row.setRunEmployee(line);
        row.setComponentId(component.getId());
        row.setCode(component.getCode().toUpperCase(Locale.ROOT));
        row.setName(component.getName());
        row.setType(ComponentType.DEDUCTION);
        row.setDisplayOrder(component.getDisplayOrder());
        row.setShowOnPayslip(component.isShowOnPayslip());
        row.setFullAmount(d.tds());
        row.setEarnedAmount(d.tds());
        String snapshot = "INCOME_TAX FY " + d.financialYear() + " " + d.regime() + " annualTax="
                + d.plan().annual().totalTax().toPlainString() + " deducted="
                + d.plan().taxAlreadyDeducted().toPlainString() + " remaining=" + d.plan().remainingTax().toPlainString()
                + " months=" + d.plan().remainingMonths();
        row.setRuleSnapshot(snapshot.length() > 590 ? snapshot.substring(0, 590) : snapshot);
        line.getComponents().add(row);
        return d.tds();
    }

    // ------------------------------------------------------------------ history

    /** Adds a calculation to the employee's history. Earlier rows are never changed. */
    public EmployeeTaxCalculation record(Long employeeId, YearMonth month, Long runId, String source, Decision decision,
            String actor) {
        IncomeTaxEngine.Result annual = decision.plan().annual();
        EmployeeTaxCalculation row = new EmployeeTaxCalculation();
        row.setEmployeeId(employeeId);
        row.setFinancialYear(decision.financialYear());
        row.setRegime(decision.regime());
        row.setRunId(runId);
        row.setCalcYear(month.getYear());
        row.setCalcMonth(month.getMonthValue());
        row.setSource(source);
        row.setGrossSalary(annual.grossIncome());
        row.setStandardDeduction(annual.standardDeduction());
        row.setOtherDeductions(annual.deductions());
        row.setTaxableIncome(annual.taxableIncome());
        row.setSlabDetail(slabDetail(annual));
        row.setTaxBeforeRebate(annual.taxBeforeRebate());
        row.setRebate(annual.rebate());
        row.setMarginalRelief(annual.marginalRelief());
        row.setSurcharge(annual.surcharge());
        row.setSurchargeRelief(annual.surchargeRelief());
        row.setCess(annual.cess());
        row.setTotalAnnualTax(annual.totalTax());
        row.setPreviousEmployerTds(decision.declared().previousEmployerTds() == null ? BigDecimal.ZERO
                : decision.declared().previousEmployerTds());
        row.setTaxAlreadyDeducted(decision.plan().taxAlreadyDeducted());
        row.setRemainingTax(decision.plan().remainingTax());
        row.setRemainingMonths(decision.plan().remainingMonths());
        row.setMonthlyTds(decision.tds());
        row.setCalculationDate(java.time.LocalDateTime.now());
        row.setCalculatedBy(actor);
        return calculationRepository.save(row);
    }

    private static String slabDetail(IncomeTaxEngine.Result result) {
        List<String> parts = new ArrayList<>();
        for (IncomeTaxEngine.SlabTax slab : result.slabTax()) {
            if (slab.incomeInSlab().signum() > 0) {
                parts.add(slab.from().toPlainString() + "|" + (slab.to() == null ? "" : slab.to().toPlainString()) + "|"
                        + slab.percent().stripTrailingZeros().toPlainString() + "|" + slab.incomeInSlab().toPlainString()
                        + "|" + slab.tax().toPlainString());
            }
        }
        String text = String.join(";", parts);
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }

    /** Drops the calculations written for a bill, when the bill is regenerated or deleted. */
    public void clearRun(Long runId) {
        if (runId != null) {
            calculationRepository.deleteByRunId(runId);
        }
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaxCalculation> history(Long employeeId, String financialYear) {
        return calculationRepository.findByEmployeeIdAndFinancialYearOrderByIdDesc(employeeId, financialYear);
    }

    /** The latest calculation of every employee that has one for the year. */
    @Transactional(readOnly = true)
    public Map<Long, EmployeeTaxCalculation> latestByEmployee(String financialYear) {
        Map<Long, EmployeeTaxCalculation> latest = new java.util.LinkedHashMap<>();
        for (EmployeeTaxCalculation row : calculationRepository.findByFinancialYearOrderByIdDesc(financialYear)) {
            latest.putIfAbsent(row.getEmployeeId(), row);
        }
        return latest;
    }
}
