package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * One income tax calculation of an employee, kept as history: a new calculation adds a row and never changes an
 * old one. Rows written for a bill (source RUN) go with that bill when it is regenerated or deleted.
 */
@Getter
@Setter
@Entity
@Table(name = "payroll_it_calculation", indexes = {
        @Index(name = "idx_payroll_it_calc_emp", columnList = "employee_id,financial_year"),
        @Index(name = "idx_payroll_it_calc_run", columnList = "run_id") })
public class EmployeeTaxCalculation {

    public static final String SOURCE_RUN = "RUN";
    public static final String SOURCE_MANUAL = "MANUAL";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "financial_year", nullable = false, length = 9)
    private String financialYear;

    @Column(name = "regime", nullable = false, length = 10)
    private String regime;

    /** The bill this was calculated for; empty for a calculation made from the screen. */
    @Column(name = "run_id")
    private Long runId;

    @Column(name = "calc_year")
    private int calcYear;

    @Column(name = "calc_month")
    private int calcMonth;

    @Column(name = "source", nullable = false, length = 10)
    private String source = SOURCE_MANUAL;

    @Column(name = "gross_salary", precision = 18, scale = 2)
    private BigDecimal grossSalary = BigDecimal.ZERO;

    @Column(name = "standard_deduction", precision = 18, scale = 2)
    private BigDecimal standardDeduction = BigDecimal.ZERO;

    @Column(name = "other_deductions", precision = 18, scale = 2)
    private BigDecimal otherDeductions = BigDecimal.ZERO;

    @Column(name = "taxable_income", precision = 18, scale = 2)
    private BigDecimal taxableIncome = BigDecimal.ZERO;

    /** One line per slab: from|to|percent|income in slab|tax, separated by semicolons. */
    @Column(name = "slab_detail", length = 1000)
    private String slabDetail;

    @Column(name = "tax_before_rebate", precision = 18, scale = 2)
    private BigDecimal taxBeforeRebate = BigDecimal.ZERO;

    @Column(name = "rebate", precision = 18, scale = 2)
    private BigDecimal rebate = BigDecimal.ZERO;

    @Column(name = "marginal_relief", precision = 18, scale = 2)
    private BigDecimal marginalRelief = BigDecimal.ZERO;

    @Column(name = "surcharge", precision = 18, scale = 2)
    private BigDecimal surcharge = BigDecimal.ZERO;

    @Column(name = "surcharge_relief", precision = 18, scale = 2)
    private BigDecimal surchargeRelief = BigDecimal.ZERO;

    @Column(name = "cess", precision = 18, scale = 2)
    private BigDecimal cess = BigDecimal.ZERO;

    @Column(name = "total_annual_tax", precision = 18, scale = 2)
    private BigDecimal totalAnnualTax = BigDecimal.ZERO;

    @Column(name = "prev_employer_tds", precision = 18, scale = 2)
    private BigDecimal previousEmployerTds = BigDecimal.ZERO;

    /** TDS already deducted in this year, previous employer included. */
    @Column(name = "tax_already_deducted", precision = 18, scale = 2)
    private BigDecimal taxAlreadyDeducted = BigDecimal.ZERO;

    @Column(name = "remaining_tax", precision = 18, scale = 2)
    private BigDecimal remainingTax = BigDecimal.ZERO;

    @Column(name = "remaining_months")
    private int remainingMonths;

    @Column(name = "monthly_tds", precision = 18, scale = 2)
    private BigDecimal monthlyTds = BigDecimal.ZERO;

    @Column(name = "calculation_date", nullable = false)
    private LocalDateTime calculationDate = LocalDateTime.now();

    @Column(name = "calculated_by", length = 100)
    private String calculatedBy;
}
