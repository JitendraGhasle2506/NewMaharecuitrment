package com.maharecruitment.gov.in.payroll.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure income tax arithmetic (no Spring, no database). Every rate, limit and slab arrives in {@link Rules}, which the
 * service loads from the database, so nothing about a financial year is fixed in code.
 *
 * <p>Order of calculation: taxable income, progressive slab tax, Section 87A rebate (or its marginal relief just
 * above the limit), surcharge (with its marginal relief at each threshold), health and education cess, rounding of
 * the total (Section 288B).
 */
public final class IncomeTaxEngine {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private IncomeTaxEngine() {
    }

    /** One slab. {@code max} is null for the open ended top slab. */
    public record SlabRule(BigDecimal min, BigDecimal max, BigDecimal percent) {
    }

    /** Surcharge of {@code percent} on the income that exceeds {@code threshold}. */
    public record SurchargeRule(BigDecimal threshold, BigDecimal percent) {
    }

    public record Rules(String financialYear, String regime, BigDecimal standardDeduction, BigDecimal rebateLimit,
            BigDecimal maxRebate, BigDecimal cessPercent, boolean deductionsAllowed, int roundingUnit,
            List<SlabRule> slabs, List<SurchargeRule> surcharges) {
    }

    /** What is taxed. {@code salary} is for the whole year (paid plus projected) from the current employer. */
    public record Income(BigDecimal salary, BigDecimal previousEmployerSalary, BigDecimal otherIncome,
            BigDecimal deductions, boolean resident) {
    }

    public record SlabTax(BigDecimal from, BigDecimal to, BigDecimal percent, BigDecimal incomeInSlab, BigDecimal tax) {
    }

    public record Result(BigDecimal grossIncome, BigDecimal standardDeduction, BigDecimal deductions,
            BigDecimal taxableIncome, List<SlabTax> slabTax, BigDecimal taxBeforeRebate, BigDecimal rebate,
            BigDecimal marginalRelief, BigDecimal taxAfterRelief, BigDecimal surchargePercent, BigDecimal surcharge,
            BigDecimal surchargeRelief, BigDecimal cess, BigDecimal roundingAdjustment, BigDecimal totalTax) {
    }

    // ------------------------------------------------------------------ annual tax

    public static Result calculate(Rules rules, Income income) {
        BigDecimal salary = nz(income.salary()).add(nz(income.previousEmployerSalary()));
        BigDecimal gross = salary.add(nz(income.otherIncome()));
        // the standard deduction is against salary only and cannot exceed it
        BigDecimal standard = nz(rules.standardDeduction()).min(salary.max(BigDecimal.ZERO));
        BigDecimal deductions = rules.deductionsAllowed() ? nz(income.deductions()) : BigDecimal.ZERO;
        BigDecimal taxable = gross.subtract(standard).subtract(deductions).max(BigDecimal.ZERO);
        taxable = roundToUnit(taxable, rules.roundingUnit()); // Section 288A

        List<SlabTax> slabTax = slabTax(rules, taxable);
        Core core = core(rules, taxable, income.resident());
        BigDecimal cess = core.preCess().multiply(nz(rules.cessPercent())).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal exact = core.preCess().add(cess);
        BigDecimal total = roundToUnit(exact, rules.roundingUnit()); // Section 288B
        return new Result(gross, standard, deductions, taxable, slabTax, core.tax(), core.rebate(), core.marginalRelief(),
                core.afterRelief(), core.surchargePercent(), core.surcharge(), core.surchargeRelief(), cess,
                total.subtract(exact), total);
    }

    private record Core(BigDecimal tax, BigDecimal rebate, BigDecimal marginalRelief, BigDecimal afterRelief,
            BigDecimal surchargePercent, BigDecimal surcharge, BigDecimal surchargeRelief, BigDecimal preCess) {
    }

    /** Everything up to (not including) cess. Recursive only to find the tax at a surcharge threshold. */
    private static Core core(Rules rules, BigDecimal taxable, boolean resident) {
        BigDecimal tax = slabTax(rules, taxable).stream().map(SlabTax::tax).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal rebate = BigDecimal.ZERO;
        BigDecimal marginal = BigDecimal.ZERO;
        BigDecimal limit = nz(rules.rebateLimit());
        if (resident && limit.signum() > 0 && nz(rules.maxRebate()).signum() > 0) {
            if (taxable.compareTo(limit) <= 0) {
                rebate = tax.min(rules.maxRebate());
            } else {
                // just above the limit the tax may not exceed the income earned above the limit
                BigDecimal excess = taxable.subtract(limit);
                if (tax.compareTo(excess) > 0) {
                    marginal = tax.subtract(excess);
                }
            }
        }
        BigDecimal afterRelief = tax.subtract(rebate).subtract(marginal);

        SurchargeRule band = surchargeBand(rules, taxable);
        BigDecimal percent = band == null ? BigDecimal.ZERO : band.percent();
        BigDecimal surcharge = afterRelief.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal relief = BigDecimal.ZERO;
        if (band != null && surcharge.signum() > 0) {
            // total tax with surcharge may not exceed the tax at the threshold plus the income above it
            Core atThreshold = core(rules, band.threshold(), resident);
            BigDecimal cap = atThreshold.preCess().add(taxable.subtract(band.threshold()));
            BigDecimal total = afterRelief.add(surcharge);
            if (total.compareTo(cap) > 0) {
                relief = total.subtract(cap).min(surcharge);
            }
        }
        return new Core(tax, rebate, marginal, afterRelief, percent, surcharge, relief,
                afterRelief.add(surcharge).subtract(relief));
    }

    private static SurchargeRule surchargeBand(Rules rules, BigDecimal taxable) {
        return rules.surcharges() == null ? null
                : rules.surcharges().stream().filter(s -> taxable.compareTo(s.threshold()) > 0)
                        .max(Comparator.comparing(SurchargeRule::threshold)).orElse(null);
    }

    /** Progressive: each slab taxes only the part of the income inside it. */
    static List<SlabTax> slabTax(Rules rules, BigDecimal taxable) {
        List<SlabTax> lines = new ArrayList<>();
        List<SlabRule> slabs = rules.slabs().stream().sorted(Comparator.comparing(SlabRule::min)).toList();
        for (SlabRule slab : slabs) {
            BigDecimal upper = slab.max() == null ? taxable : taxable.min(slab.max());
            BigDecimal inSlab = upper.subtract(slab.min()).max(BigDecimal.ZERO);
            BigDecimal tax = inSlab.multiply(slab.percent()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            lines.add(new SlabTax(slab.min(), slab.max(), slab.percent(), inSlab, tax));
        }
        return lines;
    }

    // ------------------------------------------------------------------ monthly TDS

    /** What the employee has already declared, independent of any one bill. */
    public record Declared(BigDecimal previousEmployerSalary, BigDecimal previousEmployerTds, BigDecimal otherIncome,
            BigDecimal deductions, boolean resident) {
    }

    /**
     * The year as known when a bill is generated: pay and TDS of the other live bills of the year, this bill, and the
     * regular months still to come at the current monthly pay.
     */
    public record Projection(BigDecimal paidTaxable, BigDecimal paidTds, BigDecimal thisBillTaxable,
            BigDecimal futureMonthlyTaxable, int futureMonths, boolean regularBill) {
    }

    public record Plan(Result annual, BigDecimal projectedSalary, BigDecimal taxAlreadyDeducted, BigDecimal remainingTax,
            int remainingMonths, BigDecimal tds) {
    }

    public static Plan plan(Rules rules, Declared declared, Projection p) {
        BigDecimal projected = nz(p.paidTaxable()).add(nz(p.thisBillTaxable()))
                .add(nz(p.futureMonthlyTaxable()).multiply(BigDecimal.valueOf(Math.max(p.futureMonths(), 0))));
        Result annual = calculate(rules, income(declared, projected));
        BigDecimal already = nz(p.paidTds()).add(nz(declared.previousEmployerTds()));
        BigDecimal remaining = annual.totalTax().subtract(already).max(BigDecimal.ZERO);

        BigDecimal tds;
        int months;
        if (p.regularBill()) {
            months = 1 + Math.max(p.futureMonths(), 0);
            tds = months <= 1 ? remaining : remaining.divide(BigDecimal.valueOf(months), 0, RoundingMode.HALF_UP);
        } else {
            // a one-off bill (supplementary, arrears): the extra annual tax it causes
            months = Math.max(p.futureMonths(), 0);
            Result without = calculate(rules, income(declared, projected.subtract(nz(p.thisBillTaxable()))));
            tds = annual.totalTax().subtract(without.totalTax()).max(BigDecimal.ZERO);
        }
        tds = tds.min(remaining).max(BigDecimal.ZERO);
        return new Plan(annual, projected, already, remaining, months, tds);
    }

    private static Income income(Declared declared, BigDecimal salary) {
        return new Income(salary, declared.previousEmployerSalary(), declared.otherIncome(), declared.deductions(),
                declared.resident());
    }

    // ------------------------------------------------------------------ helpers

    /** Round half up to a multiple of {@code unit} (10 for Sections 288A and 288B); a unit of 1 or less is whole rupees. */
    static BigDecimal roundToUnit(BigDecimal value, int unit) {
        BigDecimal step = BigDecimal.valueOf(Math.max(unit, 1));
        return value.divide(step, 0, RoundingMode.HALF_UP).multiply(step);
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
