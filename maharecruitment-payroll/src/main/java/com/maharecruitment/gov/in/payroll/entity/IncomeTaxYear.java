package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Income tax rules of one financial year and regime. Slabs and surcharge bands hang off it. */
@Getter
@Setter
@Entity
@Table(name = "payroll_it_year", indexes = @Index(name = "idx_payroll_it_year", columnList = "financial_year,regime"))
public class IncomeTaxYear extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** For example 2026-27. */
    @Column(name = "financial_year", nullable = false, length = 9)
    private String financialYear;

    /** NEW or OLD. */
    @Column(name = "regime", nullable = false, length = 10)
    private String regime = "NEW";

    @Column(name = "standard_deduction", nullable = false, precision = 18, scale = 2)
    private BigDecimal standardDeduction = BigDecimal.ZERO;

    /** Section 87A: the rebate applies when taxable income is up to this. */
    @Column(name = "rebate_limit", nullable = false, precision = 18, scale = 2)
    private BigDecimal rebateLimit = BigDecimal.ZERO;

    @Column(name = "max_rebate", nullable = false, precision = 18, scale = 2)
    private BigDecimal maxRebate = BigDecimal.ZERO;

    @Column(name = "cess_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal cessPercent = BigDecimal.valueOf(4);

    /** Whether declared deductions (80C and similar) reduce income in this regime. */
    @Column(name = "deductions_allowed", nullable = false)
    private boolean deductionsAllowed;

    /** Taxable income and tax are rounded to a multiple of this (10 under Sections 288A and 288B). */
    @Column(name = "rounding_unit", nullable = false)
    private int roundingUnit = 10;

    @Column(name = "effective_date")
    private LocalDate effectiveDate;
}
