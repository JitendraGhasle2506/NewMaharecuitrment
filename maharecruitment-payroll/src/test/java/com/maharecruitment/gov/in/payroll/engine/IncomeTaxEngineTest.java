package com.maharecruitment.gov.in.payroll.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Declared;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Income;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Plan;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Projection;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Result;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.Rules;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.SlabRule;
import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine.SurchargeRule;

/** FY 2026-27 new regime, using the configuration the database is seeded with. */
class IncomeTaxEngineTest {

    private static BigDecimal n(long value) {
        return BigDecimal.valueOf(value);
    }

    /** The same figures as income-tax-seed.sql. */
    private static Rules rules() {
        return new Rules("2026-27", "NEW", n(75_000), n(1_200_000), n(60_000), BigDecimal.valueOf(4), false, 10,
                List.of(new SlabRule(n(0), n(400_000), n(0)), new SlabRule(n(400_000), n(800_000), n(5)),
                        new SlabRule(n(800_000), n(1_200_000), n(10)), new SlabRule(n(1_200_000), n(1_600_000), n(15)),
                        new SlabRule(n(1_600_000), n(2_000_000), n(20)), new SlabRule(n(2_000_000), n(2_400_000), n(25)),
                        new SlabRule(n(2_400_000), null, n(30))),
                List.of(new SurchargeRule(n(5_000_000), n(10)), new SurchargeRule(n(10_000_000), n(15)),
                        new SurchargeRule(n(20_000_000), n(25))));
    }

    private static Result tax(long salary) {
        return IncomeTaxEngine.calculate(rules(), new Income(n(salary), null, null, null, true));
    }

    private static void assertAmount(BigDecimal actual, long expected) {
        assertThat(actual).isEqualByComparingTo(n(expected));
    }

    // ------------------------------------------------------------------ the worked examples

    @Test
    void salaryOf15LakhPaysTaxSlabBySlab() {
        Result r = tax(1_500_000);
        assertAmount(r.taxableIncome(), 1_425_000);
        assertAmount(r.slabTax().get(1).tax(), 20_000);
        assertAmount(r.slabTax().get(2).tax(), 40_000);
        assertAmount(r.slabTax().get(3).tax(), 33_750);
        assertAmount(r.taxBeforeRebate(), 93_750);
        assertAmount(r.rebate(), 0);
        assertAmount(r.cess(), 3_750);
        assertAmount(r.totalTax(), 97_500);
        assertThat(r.totalTax().divide(n(12), 0, java.math.RoundingMode.HALF_UP)).isEqualByComparingTo(n(8_125));
    }

    @Test
    void salaryOf12Lakh75ThousandIsFullyRebated() {
        Result r = tax(1_275_000);
        assertAmount(r.taxableIncome(), 1_200_000);
        assertAmount(r.taxBeforeRebate(), 60_000);
        assertAmount(r.rebate(), 60_000);
        assertAmount(r.cess(), 0);
        assertAmount(r.totalTax(), 0);
    }

    @Test
    void salaryOf12Lakh85ThousandGetsMarginalRelief() {
        Result r = tax(1_285_000);
        assertAmount(r.taxableIncome(), 1_210_000);
        assertAmount(r.taxBeforeRebate(), 61_500);
        assertAmount(r.rebate(), 0);
        assertAmount(r.marginalRelief(), 51_500);
        assertAmount(r.taxAfterRelief(), 10_000);
        assertAmount(r.cess(), 400);
        assertAmount(r.totalTax(), 10_400);
    }

    @Test
    void taxableIncomeOf12LakhIsRebated() {
        Result r = IncomeTaxEngine.calculate(rules(), new Income(n(1_200_000 + 75_000), null, null, null, true));
        assertAmount(r.taxableIncome(), 1_200_000);
        assertAmount(r.totalTax(), 0);
    }

    // ------------------------------------------------------------------ higher incomes

    @Test
    void salaryOf20Lakh() {
        Result r = tax(2_000_000);
        assertAmount(r.taxableIncome(), 1_925_000);
        assertAmount(r.taxBeforeRebate(), 185_000); // 20k + 40k + 60k + 65k
        assertAmount(r.totalTax(), 192_400);
    }

    @Test
    void salaryOf25Lakh() {
        Result r = tax(2_500_000);
        assertAmount(r.taxableIncome(), 2_425_000);
        assertAmount(r.taxBeforeRebate(), 307_500);
        assertAmount(r.totalTax(), 319_800);
    }

    @Test
    void zeroSalaryHasNoTax() {
        Result r = tax(0);
        assertAmount(r.taxableIncome(), 0);
        assertAmount(r.standardDeduction(), 0);
        assertAmount(r.totalTax(), 0);
    }

    @Test
    void aNonResidentGetsNoRebate() {
        Result r = IncomeTaxEngine.calculate(rules(), new Income(n(1_275_000), null, null, null, false));
        assertAmount(r.rebate(), 0);
        assertAmount(r.taxBeforeRebate(), 60_000);
        assertAmount(r.totalTax(), 62_400);
    }

    @Test
    void deductionsAreIgnoredWhenTheRegimeDoesNotAllowThem() {
        Result r = IncomeTaxEngine.calculate(rules(), new Income(n(1_500_000), null, null, n(150_000), true));
        assertAmount(r.deductions(), 0);
        assertAmount(r.totalTax(), 97_500);
    }

    // ------------------------------------------------------------------ surcharge

    @Test
    void noSurchargeAtTheThresholdItself() {
        Result r = tax(5_075_000); // taxable exactly 50,00,000
        assertAmount(r.taxableIncome(), 5_000_000);
        assertAmount(r.surcharge(), 0);
        assertAmount(r.taxBeforeRebate(), 1_080_000);
    }

    @Test
    void surchargeAbove50LakhIsLimitedByMarginalRelief() {
        Result r = tax(5_175_000); // taxable 51,00,000: tax 11,10,000, surcharge 1,11,000
        assertAmount(r.taxableIncome(), 5_100_000);
        assertAmount(r.surcharge(), 111_000);
        assertAmount(r.surchargeRelief(), 41_000); // total capped at 10,80,000 + 1,00,000
        assertAmount(r.cess(), 47_200);
        assertAmount(r.totalTax(), 1_227_200);
    }

    @Test
    void surchargeBecomesFullOnceTheExtraIncomeCoversIt() {
        Result r = tax(6_075_000); // taxable 60,00,000: tax 13,80,000, surcharge 10%
        assertAmount(r.taxBeforeRebate(), 1_380_000);
        assertAmount(r.surcharge(), 138_000);
        assertAmount(r.surchargeRelief(), 0);
        assertAmount(r.cess(), 60_720);
        assertAmount(r.totalTax(), 1_578_720);
    }

    @Test
    void surchargeOf15PercentAboveOneCroreWithRelief() {
        Result r = tax(10_075_000 + 100_000); // taxable 1,01,00,000
        assertThat(r.surchargePercent()).isEqualByComparingTo(n(15));
        BigDecimal atThreshold = tax(10_075_000).taxBeforeRebate().add(tax(10_075_000).surcharge())
                .subtract(tax(10_075_000).surchargeRelief());
        // tax plus surcharge never exceeds the tax at one crore plus the income above it
        BigDecimal before = r.taxAfterRelief().add(r.surcharge()).subtract(r.surchargeRelief());
        assertThat(before).isLessThanOrEqualTo(atThreshold.add(n(100_000)));
    }

    // ------------------------------------------------------------------ monthly TDS

    private static final Declared NOTHING = new Declared(null, null, null, null, true);

    @Test
    void monthlyTdsOfAFullYearSplitsTheAnnualTaxEvenly() {
        // 1,25,000 a month: 15,00,000 for the year
        Plan april = IncomeTaxEngine.plan(rules(), NOTHING,
                new Projection(n(0), n(0), n(125_000), n(125_000), 11, true));
        assertAmount(april.annual().totalTax(), 97_500);
        assertThat(april.remainingMonths()).isEqualTo(12);
        assertAmount(april.tds(), 8_125);
    }

    @Test
    void newEmployeeJoiningMidYearIsProjectedOverTheMonthsLeft() {
        // joins in October: 6 months of 3,00,000
        Plan october = IncomeTaxEngine.plan(rules(), NOTHING,
                new Projection(n(0), n(0), n(300_000), n(300_000), 5, true));
        assertAmount(october.projectedSalary(), 1_800_000);
        assertAmount(october.annual().totalTax(), 150_800);
        assertThat(october.remainingMonths()).isEqualTo(6);
        assertAmount(october.tds(), 25_133);
    }

    @Test
    void previousEmployerSalaryAndTdsAreCreditedInTheYear() {
        Declared declared = new Declared(n(600_000), n(20_000), null, null, true);
        // 6 months of 1,50,000 here + 6,00,000 earlier = 15,00,000
        Plan october = IncomeTaxEngine.plan(rules(), declared,
                new Projection(n(0), n(0), n(150_000), n(150_000), 5, true));
        assertAmount(october.annual().totalTax(), 97_500);
        assertAmount(october.taxAlreadyDeducted(), 20_000);
        assertAmount(october.remainingTax(), 77_500);
        assertAmount(october.tds(), 12_917); // 77,500 over 6 months
    }

    @Test
    void aSalaryRevisionIsSpreadOverTheRemainingMonths() {
        // April to September at 1,00,000 (tax deducted so far from the first plan), then 1,50,000 from October
        BigDecimal paid = n(600_000);
        Plan before = IncomeTaxEngine.plan(rules(), NOTHING, new Projection(n(0), n(0), n(100_000), n(100_000), 11, true));
        assertAmount(before.annual().totalTax(), 0); // 12,00,000 gross is under the rebate
        BigDecimal deducted = before.tds().multiply(n(6));
        assertAmount(deducted, 0);

        Plan revised = IncomeTaxEngine.plan(rules(), NOTHING, new Projection(paid, deducted, n(150_000), n(150_000), 5, true));
        // 6,00,000 + 6 x 1,50,000 = 15,00,000
        assertAmount(revised.projectedSalary(), 1_500_000);
        assertAmount(revised.annual().totalTax(), 97_500);
        assertAmount(revised.tds(), 16_250); // the whole tax falls on the six remaining months
    }

    @Test
    void eachMonthRecalculatesAgainstWhatWasAlreadyDeducted() {
        // salary constant at 1,25,000: every month takes the same TDS and the year closes on the annual tax
        BigDecimal paidTaxable = BigDecimal.ZERO;
        BigDecimal paidTds = BigDecimal.ZERO;
        for (int month = 0; month < 12; month++) {
            Plan plan = IncomeTaxEngine.plan(rules(), NOTHING,
                    new Projection(paidTaxable, paidTds, n(125_000), n(125_000), 11 - month, true));
            assertAmount(plan.tds(), 8_125);
            paidTaxable = paidTaxable.add(n(125_000));
            paidTds = paidTds.add(plan.tds());
        }
        assertAmount(paidTds, 97_500);
    }

    @Test
    void lastMonthAbsorbsTheRoundingLeftOver() {
        BigDecimal paidTaxable = BigDecimal.ZERO;
        BigDecimal paidTds = BigDecimal.ZERO;
        for (int month = 0; month < 12; month++) {
            Plan plan = IncomeTaxEngine.plan(rules(), NOTHING,
                    new Projection(paidTaxable, paidTds, n(133_333), n(133_333), 11 - month, true));
            paidTaxable = paidTaxable.add(n(133_333));
            paidTds = paidTds.add(plan.tds());
        }
        Result annual = IncomeTaxEngine.calculate(rules(), new Income(paidTaxable, null, null, null, true));
        assertAmount(paidTds, annual.totalTax().longValue());
    }

    @Test
    void aBonusBillIsTaxedByTheExtraTaxItCauses() {
        // salary 1,25,000 a month for 12 months, then a one-off 5,00,000 supplementary bill in March
        Plan bonus = IncomeTaxEngine.plan(rules(), NOTHING,
                new Projection(n(1_500_000), n(97_500), n(500_000), n(0), 0, false));
        Result without = IncomeTaxEngine.calculate(rules(), new Income(n(1_500_000), null, null, null, true));
        assertAmount(without.totalTax(), 97_500);
        // 20,00,000 gross: taxable 19,25,000, tax 1,92,400; the bonus adds 94,900
        assertAmount(bonus.annual().totalTax(), 192_400);
        assertAmount(bonus.tds(), 94_900);
    }

    @Test
    void tdsIsNeverNegativeWhenTooMuchWasDeductedEarlier() {
        Plan plan = IncomeTaxEngine.plan(rules(), NOTHING,
                new Projection(n(1_000_000), n(50_000), n(100_000), n(100_000), 0, true));
        assertAmount(plan.remainingTax(), 0);
        assertAmount(plan.tds(), 0);
    }

    @Test
    void resignedEmployeeSettlesTheWholeRemainingTaxInTheLastBill() {
        // 1,25,000 for 8 months then leaves: annual 10,00,000, no tax after the rebate
        Plan last = IncomeTaxEngine.plan(rules(), NOTHING,
                new Projection(n(875_000), n(0), n(125_000), n(125_000), 0, true));
        assertAmount(last.projectedSalary(), 1_000_000);
        assertAmount(last.tds(), 0);
    }
}
