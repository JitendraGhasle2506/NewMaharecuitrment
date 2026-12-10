package com.maharecruitment.gov.in.payroll.engine;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * Small, safe arithmetic evaluator for payroll formulas. Supports numbers, variables, + - * / ( ),
 * unary minus and the functions MIN, MAX, ABS, ROUND (to whole number) and FLOOR / CEIL.
 * There is no reflection, no method call and no access to anything outside the supplied variables.
 */
public final class ExpressionEvaluator {

    private static final MathContext MC = MathContext.DECIMAL64;

    private final String text;
    private final Function<String, BigDecimal> variables;
    private final Set<String> seen = new LinkedHashSet<>();
    private int pos;

    private ExpressionEvaluator(String text, Function<String, BigDecimal> variables) {
        this.text = text == null ? "" : text;
        this.variables = variables;
    }

    public static BigDecimal evaluate(String expression, Function<String, BigDecimal> variables) {
        ExpressionEvaluator evaluator = new ExpressionEvaluator(expression, variables);
        evaluator.skipSpaces();
        if (evaluator.pos >= evaluator.text.length()) {
            throw new IllegalArgumentException("Formula is empty");
        }
        BigDecimal result = evaluator.parseSum();
        evaluator.skipSpaces();
        if (evaluator.pos < evaluator.text.length()) {
            throw new IllegalArgumentException("Unexpected '" + evaluator.text.charAt(evaluator.pos)
                    + "' at position " + (evaluator.pos + 1));
        }
        return result;
    }

    /** Names of the variables used by the expression. Throws IllegalArgumentException when it is not valid. */
    public static Set<String> variablesOf(String expression) {
        ExpressionEvaluator evaluator = new ExpressionEvaluator(expression, name -> BigDecimal.ONE);
        evaluator.skipSpaces();
        if (evaluator.pos >= evaluator.text.length()) {
            throw new IllegalArgumentException("Formula is empty");
        }
        evaluator.parseSum();
        evaluator.skipSpaces();
        if (evaluator.pos < evaluator.text.length()) {
            throw new IllegalArgumentException("Unexpected '" + evaluator.text.charAt(evaluator.pos)
                    + "' at position " + (evaluator.pos + 1));
        }
        return evaluator.seen;
    }

    private BigDecimal parseSum() {
        BigDecimal value = parseProduct();
        while (true) {
            skipSpaces();
            if (match('+')) {
                value = value.add(parseProduct());
            } else if (match('-')) {
                value = value.subtract(parseProduct());
            } else {
                return value;
            }
        }
    }

    private BigDecimal parseProduct() {
        BigDecimal value = parseUnary();
        while (true) {
            skipSpaces();
            if (match('*')) {
                value = value.multiply(parseUnary(), MC);
            } else if (match('/')) {
                BigDecimal divisor = parseUnary();
                if (divisor.signum() == 0) {
                    throw new IllegalArgumentException("Division by zero");
                }
                value = value.divide(divisor, MC);
            } else {
                return value;
            }
        }
    }

    private BigDecimal parseUnary() {
        skipSpaces();
        if (match('-')) {
            return parseUnary().negate();
        }
        if (match('+')) {
            return parseUnary();
        }
        return parsePrimary();
    }

    private BigDecimal parsePrimary() {
        skipSpaces();
        if (pos >= text.length()) {
            throw new IllegalArgumentException("Formula ends unexpectedly");
        }
        char c = text.charAt(pos);
        if (c == '(') {
            pos++;
            BigDecimal inner = parseSum();
            skipSpaces();
            if (!match(')')) {
                throw new IllegalArgumentException("Missing ')'");
            }
            return inner;
        }
        if (Character.isDigit(c) || c == '.') {
            int start = pos;
            while (pos < text.length() && (Character.isDigit(text.charAt(pos)) || text.charAt(pos) == '.')) {
                pos++;
            }
            try {
                return new BigDecimal(text.substring(start, pos));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid number '" + text.substring(start, pos) + "'");
            }
        }
        if (Character.isLetter(c) || c == '_') {
            int start = pos;
            while (pos < text.length() && (Character.isLetterOrDigit(text.charAt(pos)) || text.charAt(pos) == '_')) {
                pos++;
            }
            String name = text.substring(start, pos).toUpperCase(Locale.ROOT);
            skipSpaces();
            if (pos < text.length() && text.charAt(pos) == '(') {
                pos++;
                List<BigDecimal> args = new ArrayList<>();
                skipSpaces();
                if (!match(')')) {
                    do {
                        args.add(parseSum());
                        skipSpaces();
                    } while (match(','));
                    if (!match(')')) {
                        throw new IllegalArgumentException("Missing ')' after " + name);
                    }
                }
                return applyFunction(name, args);
            }
            seen.add(name);
            BigDecimal value = variables.apply(name);
            if (value == null) {
                throw new IllegalArgumentException("Unknown variable " + name);
            }
            return value;
        }
        throw new IllegalArgumentException("Unexpected '" + c + "' at position " + (pos + 1));
    }

    private static BigDecimal applyFunction(String name, List<BigDecimal> args) {
        switch (name) {
            case "MIN":
                requireArgs(name, args, 2, Integer.MAX_VALUE);
                return args.stream().reduce(BigDecimal::min).orElseThrow();
            case "MAX":
                requireArgs(name, args, 2, Integer.MAX_VALUE);
                return args.stream().reduce(BigDecimal::max).orElseThrow();
            case "ABS":
                requireArgs(name, args, 1, 1);
                return args.get(0).abs();
            case "ROUND":
                requireArgs(name, args, 1, 1);
                return args.get(0).setScale(0, java.math.RoundingMode.HALF_UP);
            case "FLOOR":
                requireArgs(name, args, 1, 1);
                return args.get(0).setScale(0, java.math.RoundingMode.FLOOR);
            case "CEIL":
                requireArgs(name, args, 1, 1);
                return args.get(0).setScale(0, java.math.RoundingMode.CEILING);
            default:
                throw new IllegalArgumentException("Unknown function " + name);
        }
    }

    private static void requireArgs(String name, List<BigDecimal> args, int min, int max) {
        if (args.size() < min || args.size() > max) {
            throw new IllegalArgumentException(name + " needs " + (max == Integer.MAX_VALUE ? "at least " + min : String.valueOf(min))
                    + " argument(s)");
        }
    }

    private boolean match(char expected) {
        if (pos < text.length() && text.charAt(pos) == expected) {
            pos++;
            return true;
        }
        return false;
    }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
            pos++;
        }
    }
}
