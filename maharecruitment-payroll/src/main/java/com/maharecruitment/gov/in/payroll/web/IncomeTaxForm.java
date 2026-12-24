package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import com.maharecruitment.gov.in.payroll.service.IncomeTaxService;

/** Parsing helpers shared by the income tax screens. Bad input becomes an IllegalArgumentException with a plain message. */
final class IncomeTaxForm {

    /** View names of the income tax screens. */
    static final String VIEW_CONFIG = "payroll/income-tax-config";
    static final String VIEW_DECLARATION = "payroll/income-tax-declaration";
    static final String VIEW_CALCULATION = "payroll/income-tax-calculation";
    static final String VIEW_DASHBOARD = "payroll/income-tax-dashboard";

    private IncomeTaxForm() {
    }

    static BigDecimal decimal(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        try {
            return new BigDecimal(value.trim().replace(",", ""));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " is not a number: " + value);
        }
    }

    static BigDecimal decimalOrZero(String value, String label) {
        return value == null || value.isBlank() ? BigDecimal.ZERO : decimal(value, label);
    }

    static BigDecimal decimalOrNull(String value, String label) {
        return value == null || value.isBlank() ? null : decimal(value, label);
    }

    static int integer(String value, String label) {
        try {
            return Integer.parseInt(value.trim());
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(label + " must be a whole number");
        }
    }

    static LocalDate date(String value, String label) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (java.time.format.DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " is not a valid date");
        }
    }

    static YearMonth month(String value) {
        if (value == null || value.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(value.trim());
        } catch (java.time.format.DateTimeParseException ex) {
            throw new IllegalArgumentException("Month must look like 2026-04");
        }
    }

    /** The financial year asked for, or the current one. */
    static String financialYear(String value) {
        return value == null || value.isBlank() ? IncomeTaxService.financialYearOf(YearMonth.now())
                : IncomeTaxService.requireFinancialYear(value.trim());
    }
}
