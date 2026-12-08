package com.maharecruitment.gov.in.payroll.engine;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

import com.maharecruitment.gov.in.payroll.entity.CalcMethod;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;

/**
 * Turns a salary structure (a list of rules) into component amounts. It holds no state and does no I/O,
 * so the same rules and inputs always give the same figures.
 *
 * <p>Rules run in sequence order. A rule may use the amounts of earlier rules by their component code, plus
 * INPUT, CTC and the context values (DAYS_IN_MONTH, PAID_DAYS, LOP_DAYS). BALANCING rules run last.
 * Amounts of a rule that is "absolute" (fixed, formula, override, balancing) are multiplied by the proration
 * factor when the rule is marked prorate. Percent and slab rules inherit proration from the components they use.
 */
public final class SalaryCalculator {

    private SalaryCalculator() {
    }

    /** One rule, detached from JPA so the engine can be tested without a database. */
    public record Rule(
            String code,
            String name,
            ComponentType type,
            int displayOrder,
            boolean showOnPayslip,
            CalcMethod method,
            BigDecimal value,
            List<String> baseCodes,
            String formula,
            String slabGroup,
            BigDecimal min,
            BigDecimal max,
            boolean prorate,
            String roundingMode,
            Integer roundingScale) {

        /** Rule with the global rounding. */
        public Rule(String code, String name, ComponentType type, int displayOrder, boolean showOnPayslip,
                CalcMethod method, BigDecimal value, List<String> baseCodes, String formula, String slabGroup,
                BigDecimal min, BigDecimal max, boolean prorate) {
            this(code, name, type, displayOrder, showOnPayslip, method, value, baseCodes, formula, slabGroup, min, max,
                    prorate, null, null);
        }

        public Rule withProrate(boolean newProrate) {
            return new Rule(code, name, type, displayOrder, showOnPayslip, method, value, baseCodes, formula, slabGroup,
                    min, max, newProrate, roundingMode, roundingScale);
        }

        public static List<String> splitCodes(String csv) {
            if (csv == null || csv.isBlank()) {
                return List.of();
            }
            return Arrays.stream(csv.split("[,;]"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(s -> s.toUpperCase(Locale.ROOT))
                    .toList();
        }
    }

    /** Employee level inputs. */
    public record Inputs(BigDecimal input, BigDecimal ctc, Map<String, BigDecimal> overrides) {
        public Inputs {
            input = input == null ? BigDecimal.ZERO : input;
            ctc = ctc == null ? BigDecimal.ZERO : ctc;
            overrides = overrides == null ? Map.of() : overrides;
        }
    }

    /**
     * @param rules rules in execution order
     * @param factor paid days / days in month (1 for the full month figures)
     * @param full amounts of the full month pass; needed only for BALANCING rules when factor is not 1
     * @param context extra variables such as DAYS_IN_MONTH, PAID_DAYS, LOP_DAYS
     * @param slabLookup (slabGroup, basis) to slab amount
     * @param scale decimal places for amounts (0 for whole rupees)
     */
    public static Map<String, BigDecimal> calculate(
            List<Rule> rules,
            Inputs inputs,
            BigDecimal factor,
            Map<String, BigDecimal> full,
            Map<String, BigDecimal> context,
            BiFunction<String, BigDecimal, BigDecimal> slabLookup,
            int scale) {

        Map<String, BigDecimal> result = new LinkedHashMap<>();
        List<Rule> balancing = new ArrayList<>();
        boolean prorated = factor.compareTo(BigDecimal.ONE) != 0;

        for (Rule rule : rules) {
            if (rule.method() == CalcMethod.BALANCING) {
                balancing.add(rule);
                continue;
            }
            BigDecimal override = inputs.overrides().get(rule.code());
            BigDecimal amount;
            boolean absolute;
            if (override != null) {
                amount = override;
                absolute = true;
            } else {
                switch (rule.method()) {
                    case FIXED:
                    case INPUT_MONTHLY:
                        amount = nz(rule.value());
                        absolute = true;
                        break;
                    case PERCENT_OF_COMPONENTS:
                        amount = sum(rule.baseCodes(), result, inputs, context)
                                .multiply(nz(rule.value())).divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
                        absolute = false;
                        break;
                    case SLAB:
                        amount = nz(slabLookup.apply(rule.slabGroup(), sum(rule.baseCodes(), result, inputs, context)));
                        absolute = false;
                        break;
                    case FORMULA:
                        amount = ExpressionEvaluator.evaluate(rule.formula(), name -> variable(name, result, inputs, context));
                        absolute = true;
                        break;
                    default:
                        throw new IllegalStateException("Unsupported method " + rule.method());
                }
            }
            if (absolute && prorated && rule.prorate()) {
                amount = amount.multiply(factor);
            }
            result.put(rule.code(), finish(amount, rule, scale));
        }

        for (Rule rule : balancing) {
            BigDecimal amount;
            BigDecimal balanceOverride = inputs.overrides().get(rule.code());
            if (balanceOverride != null) {
                // an amount typed for this employee (0 = no such allowance) replaces the balancing figure
                amount = balanceOverride;
                if (prorated && rule.prorate()) {
                    amount = amount.multiply(factor);
                }
            } else if (!prorated) {
                BigDecimal others = BigDecimal.ZERO;
                for (Rule other : rules) {
                    if (other.method() != CalcMethod.BALANCING && other.type() != ComponentType.DEDUCTION
                            && result.containsKey(other.code())) {
                        others = others.add(result.get(other.code()));
                    }
                }
                // when the other components already reach the CTC the difference is nil, never a negative allowance
                amount = inputs.ctc().subtract(others).max(BigDecimal.ZERO);
            } else {
                amount = full.getOrDefault(rule.code(), BigDecimal.ZERO);
                if (rule.prorate()) {
                    amount = amount.multiply(factor);
                }
            }
            result.put(rule.code(), finish(amount, rule, scale));
        }

        // keep rule order in the result, whatever order they were calculated in
        Map<String, BigDecimal> ordered = new LinkedHashMap<>();
        for (Rule rule : rules) {
            if (result.containsKey(rule.code())) {
                ordered.put(rule.code(), result.get(rule.code()));
            }
        }
        return ordered;
    }

    public static BigDecimal total(List<Rule> rules, Map<String, BigDecimal> amounts, ComponentType... types) {
        List<ComponentType> wanted = Arrays.asList(types);
        BigDecimal total = BigDecimal.ZERO;
        for (Rule rule : rules) {
            if (wanted.contains(rule.type()) && amounts.containsKey(rule.code())) {
                total = total.add(amounts.get(rule.code()));
            }
        }
        return total;
    }

    private static BigDecimal finish(BigDecimal amount, Rule rule, int scale) {
        int places = rule.roundingScale() != null ? rule.roundingScale() : scale;
        RoundingMode mode = roundingMode(rule.roundingMode());
        BigDecimal value = amount.setScale(places, mode);
        if (rule.min() != null && value.compareTo(rule.min()) < 0) {
            value = rule.min().setScale(places, mode);
        }
        if (rule.max() != null && value.compareTo(rule.max()) > 0) {
            value = rule.max().setScale(places, mode);
        }
        return value;
    }

    /** HALF_UP, UP (away from zero), DOWN (towards zero), CEILING or FLOOR; anything else is HALF_UP. */
    public static RoundingMode roundingMode(String name) {
        if (name == null || name.isBlank()) {
            return RoundingMode.HALF_UP;
        }
        try {
            return RoundingMode.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return RoundingMode.HALF_UP;
        }
    }

    private static BigDecimal sum(List<String> codes, Map<String, BigDecimal> result, Inputs inputs,
            Map<String, BigDecimal> context) {
        BigDecimal total = BigDecimal.ZERO;
        for (String code : codes) {
            total = total.add(variable(code, result, inputs, context));
        }
        return total;
    }

    private static BigDecimal variable(String name, Map<String, BigDecimal> result, Inputs inputs,
            Map<String, BigDecimal> context) {
        String key = name.toUpperCase(Locale.ROOT);
        if ("INPUT".equals(key)) {
            return inputs.input();
        }
        if ("CTC".equals(key)) {
            return inputs.ctc();
        }
        BigDecimal value = result.get(key);
        if (value == null) {
            value = context.get(key);
        }
        if (value == null) {
            throw new IllegalArgumentException("Unknown or later component " + key
                    + " (a rule can only use components with a lower sequence number)");
        }
        return value;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
