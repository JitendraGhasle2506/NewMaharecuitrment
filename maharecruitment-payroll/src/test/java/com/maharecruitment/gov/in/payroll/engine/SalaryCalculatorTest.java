package com.maharecruitment.gov.in.payroll.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Inputs;
import com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule;
import com.maharecruitment.gov.in.payroll.entity.CalcMethod;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;

/** Reproduces the Network Support Engineer row of the MAHAIT salary sheet. */
class SalaryCalculatorTest {

    private static Rule rule(String code, ComponentType type, CalcMethod method, String value, String bases,
            String formula, boolean prorate) {
        return new Rule(code, code, type, 10, true, method, value == null ? null : new BigDecimal(value),
                Rule.splitCodes(bases), formula, null, null, null, prorate);
    }

    private static List<Rule> structure() {
        return List.of(
                rule("BASIC", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "INPUT", true),
                rule("DA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "60", "BASIC", null, true),
                rule("HRA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "30", "BASIC", null, true),
                rule("PF_ER", ComponentType.EMPLOYER_CONTRIBUTION, CalcMethod.FORMULA, null, null,
                        "MIN(0.12*(BASIC+DA),3000)", false),
                rule("OTHER", ComponentType.EARNING, CalcMethod.BALANCING, null, null, null, true),
                rule("PF_EE", ComponentType.DEDUCTION, CalcMethod.FORMULA, null, null, "PF_ER", false),
                rule("PT", ComponentType.DEDUCTION, CalcMethod.FIXED, "200", null, null, false),
                rule("HI", ComponentType.DEDUCTION, CalcMethod.INPUT_MONTHLY, "0", null, null, false));
    }

    private static final Inputs INPUTS = new Inputs(new BigDecimal("24407"), new BigDecimal("51060"),
            Map.of("HI", new BigDecimal("424")));

    @Test
    void fullMonthMatchesTheSheet() {
        List<Rule> rules = structure();
        Map<String, BigDecimal> full = SalaryCalculator.calculate(rules, INPUTS, BigDecimal.ONE, Map.of(), Map.of(),
                (g, b) -> BigDecimal.ZERO, 0);

        assertEquals(0, new BigDecimal("24407").compareTo(full.get("BASIC")));
        assertEquals(0, new BigDecimal("14644").compareTo(full.get("DA")));
        assertEquals(0, new BigDecimal("7322").compareTo(full.get("HRA")));
        assertEquals(0, new BigDecimal("3000").compareTo(full.get("PF_ER")));
        assertEquals(0, new BigDecimal("1687").compareTo(full.get("OTHER")));

        BigDecimal earnings = SalaryCalculator.total(rules, full, ComponentType.EARNING);
        BigDecimal ctc = SalaryCalculator.total(rules, full, ComponentType.EARNING, ComponentType.EMPLOYER_CONTRIBUTION);
        BigDecimal deductions = SalaryCalculator.total(rules, full, ComponentType.DEDUCTION);
        assertEquals(0, new BigDecimal("51060").compareTo(ctc));
        assertEquals(0, new BigDecimal("44436").compareTo(earnings.subtract(deductions)));
    }

    @Test
    void lossOfPayProratesEarningsAndRecomputesPf() {
        List<Rule> rules = structure();
        Map<String, BigDecimal> full = SalaryCalculator.calculate(rules, INPUTS, BigDecimal.ONE, Map.of(), Map.of(),
                (g, b) -> BigDecimal.ZERO, 0);
        BigDecimal factor = new BigDecimal("25").divide(new BigDecimal("30"), 10, RoundingMode.HALF_UP);

        Map<String, BigDecimal> earned = SalaryCalculator.calculate(rules, INPUTS, factor, full, Map.of(),
                (g, b) -> BigDecimal.ZERO, 0);

        assertEquals(0, new BigDecimal("20339").compareTo(earned.get("BASIC")));
        assertEquals(0, new BigDecimal("12203").compareTo(earned.get("DA")));
        assertEquals(0, new BigDecimal("6102").compareTo(earned.get("HRA")));
        assertEquals(0, new BigDecimal("1406").compareTo(earned.get("OTHER")));
        assertEquals(0, new BigDecimal("3000").compareTo(earned.get("PF_ER")));

        BigDecimal net = SalaryCalculator.total(rules, earned, ComponentType.EARNING)
                .subtract(SalaryCalculator.total(rules, earned, ComponentType.DEDUCTION));
        assertEquals(0, new BigDecimal("36426").compareTo(net));
    }

    private static Map<String, BigDecimal> full(List<Rule> rules, Inputs inputs) {
        return SalaryCalculator.calculate(rules, inputs, BigDecimal.ONE, Map.of(), Map.of(), (g, b) -> BigDecimal.ZERO, 0);
    }

    private static Rule withRounding(Rule r, String mode, Integer scale) {
        return new Rule(r.code(), r.name(), r.type(), r.displayOrder(), r.showOnPayslip(), r.method(), r.value(),
                r.baseCodes(), r.formula(), r.slabGroup(), r.min(), r.max(), r.prorate(), mode, scale);
    }

    @Test
    void differentDaAndHraPercentagesGiveDifferentAmounts() {
        List<Rule> rules = List.of(
                rule("BASIC", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "INPUT", true),
                rule("DA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "50", "BASIC", null, true),
                rule("HRA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "24", "BASIC", null, true));
        Map<String, BigDecimal> amounts = full(rules, new Inputs(new BigDecimal("20000"), null, null));
        assertEquals(0, new BigDecimal("10000").compareTo(amounts.get("DA")));
        assertEquals(0, new BigDecimal("4800").compareTo(amounts.get("HRA")));
    }

    @Test
    void employerPfFollowsItsConfiguredLimit() {
        // limit 15000 wage ceiling x 12% = 1800 on a high Basic; below the limit it is simply 12%
        List<Rule> rules = List.of(
                rule("BASIC", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "INPUT", true),
                rule("DA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "60", "BASIC", null, true),
                rule("PF_ER", ComponentType.EMPLOYER_CONTRIBUTION, CalcMethod.FORMULA, null, null,
                        "MIN(0.12*(BASIC+DA),1800)", false));
        assertEquals(0, new BigDecimal("1800").compareTo(full(rules, new Inputs(new BigDecimal("30000"), null, null)).get("PF_ER")));
        assertEquals(0, new BigDecimal("960").compareTo(full(rules, new Inputs(new BigDecimal("5000"), null, null)).get("PF_ER")));
        // the same limit can be set as the rule maximum instead of inside the formula
        List<Rule> capped = List.of(
                rule("BASIC", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "INPUT", true),
                new Rule("PF_ER", "PF_ER", ComponentType.EMPLOYER_CONTRIBUTION, 10, false, CalcMethod.PERCENT_OF_COMPONENTS,
                        new BigDecimal("12"), List.of("BASIC"), null, null, null, new BigDecimal("1500"), false));
        assertEquals(0, new BigDecimal("1500").compareTo(full(capped, new Inputs(new BigDecimal("40000"), null, null)).get("PF_ER")));
    }

    @Test
    void employeeWithNoPfHasZeroPfBothSides() {
        Inputs noPf = new Inputs(new BigDecimal("24407"), new BigDecimal("51060"),
                Map.of("PF_ER", BigDecimal.ZERO, "HI", new BigDecimal("424")));
        Map<String, BigDecimal> amounts = full(structure(), noPf);
        assertEquals(0, amounts.get("PF_ER").signum());
        assertEquals(0, amounts.get("PF_EE").signum()); // PF_EE = PF_ER
        // the CTC difference grows by what is no longer spent on PF
        assertEquals(0, new BigDecimal("4687").compareTo(amounts.get("OTHER")));
    }

    @Test
    void employeeWithNoOtherAllowanceGetsNone() {
        Inputs noOther = new Inputs(new BigDecimal("24407"), new BigDecimal("51060"),
                Map.of("OTHER", BigDecimal.ZERO, "HI", new BigDecimal("424")));
        Map<String, BigDecimal> amounts = full(structure(), noOther);
        assertEquals(0, amounts.get("OTHER").signum());
        // and also when the month is prorated for loss of pay
        BigDecimal factor = new BigDecimal("25").divide(new BigDecimal("30"), 10, RoundingMode.HALF_UP);
        Map<String, BigDecimal> earned = SalaryCalculator.calculate(structure(), noOther, factor, amounts, Map.of(),
                (g, b) -> BigDecimal.ZERO, 0);
        assertEquals(0, earned.get("OTHER").signum());
    }

    @Test
    void employeeWithOnlyBasicIsPaidBasicAlone() {
        List<Rule> basicOnly = List.of(rule("BASIC", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "INPUT", true));
        Map<String, BigDecimal> amounts = full(basicOnly, new Inputs(new BigDecimal("18000"), null, null));
        assertEquals(1, amounts.size());
        assertEquals(0, new BigDecimal("18000").compareTo(amounts.get("BASIC")));
    }

    @Test
    void ctcBalancingNeverGoesNegative() {
        // CTC 30000 is below Basic + DA + HRA + PF: the difference is nil, not a negative allowance
        Inputs low = new Inputs(new BigDecimal("24407"), new BigDecimal("30000"), Map.of("HI", new BigDecimal("424")));
        Map<String, BigDecimal> amounts = full(structure(), low);
        assertEquals(0, amounts.get("OTHER").signum());
        // a positive difference still balances to the CTC exactly
        assertEquals(0, new BigDecimal("1687").compareTo(full(structure(), INPUTS).get("OTHER")));
    }

    @Test
    void roundingIsConfigurablePerComponent() {
        List<Rule> rules = List.of(
                rule("BASIC", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "INPUT", true),
                withRounding(rule("DA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "60", "BASIC", null, true), "UP", null),
                withRounding(rule("HRA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "30", "BASIC", null, true), "DOWN", null),
                withRounding(rule("TA", ComponentType.EARNING, CalcMethod.PERCENT_OF_COMPONENTS, "10", "BASIC", null, true), null, 2));
        // Basic 24407: DA 14644.2 -> 14645 (up), HRA 7322.1 -> 7322 (down), TA 2440.7 kept to 2 decimals
        Map<String, BigDecimal> amounts = full(rules, new Inputs(new BigDecimal("24407"), null, null));
        assertEquals(0, new BigDecimal("24407").compareTo(amounts.get("BASIC")));
        assertEquals(0, new BigDecimal("14645").compareTo(amounts.get("DA")));
        assertEquals(0, new BigDecimal("7322").compareTo(amounts.get("HRA")));
        assertEquals(0, new BigDecimal("2440.70").compareTo(amounts.get("TA")));
        assertEquals(2, amounts.get("TA").scale());
    }

    @Test
    void formulaCannotUseLaterOrUnknownComponents() {
        List<Rule> rules = List.of(rule("A", ComponentType.EARNING, CalcMethod.FORMULA, null, null, "B+1", false));
        assertThrows(IllegalArgumentException.class, () -> SalaryCalculator.calculate(rules, INPUTS, BigDecimal.ONE,
                Map.of(), Map.of(), (g, b) -> BigDecimal.ZERO, 0));
    }

    @Test
    void expressionEvaluatorHandlesPrecedenceFunctionsAndRejectsGarbage() {
        assertEquals(0, new BigDecimal("14").compareTo(ExpressionEvaluator.evaluate("2+3*4", n -> null)));
        assertEquals(0, new BigDecimal("3").compareTo(ExpressionEvaluator.evaluate("MIN(10, 3, 7)", n -> null)));
        assertEquals(0, new BigDecimal("-5").compareTo(ExpressionEvaluator.evaluate("-(2+3)", n -> null)));
        assertEquals(java.util.Set.of("BASIC", "DA"), ExpressionEvaluator.variablesOf("0.12*(basic+da)"));
        assertThrows(IllegalArgumentException.class, () -> ExpressionEvaluator.evaluate("1/0", n -> null));
        assertThrows(IllegalArgumentException.class, () -> ExpressionEvaluator.evaluate("Runtime.exec(1)", n -> null));
        assertThrows(IllegalArgumentException.class, () -> ExpressionEvaluator.evaluate("2+", n -> null));
    }
}
