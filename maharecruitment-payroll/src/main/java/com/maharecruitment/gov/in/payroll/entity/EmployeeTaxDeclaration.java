package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** What an employee declares for a financial year. One row per employee and year; DRAFT rows are not used for tax. */
@Getter
@Setter
@Entity
@Table(name = "payroll_it_declaration", indexes = @Index(name = "idx_payroll_it_decl", columnList = "employee_id,financial_year"))
public class EmployeeTaxDeclaration extends PayrollBaseEntity {

    public static final String DRAFT = "DRAFT";
    public static final String SUBMITTED = "SUBMITTED";
    public static final String VERIFIED = "VERIFIED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "financial_year", nullable = false, length = 9)
    private String financialYear;

    @Column(name = "regime", nullable = false, length = 10)
    private String regime = "NEW";

    @Column(name = "resident", nullable = false)
    private boolean resident = true;

    @Column(name = "prev_employer_salary", nullable = false, precision = 18, scale = 2)
    private BigDecimal previousEmployerSalary = BigDecimal.ZERO;

    @Column(name = "prev_employer_tds", nullable = false, precision = 18, scale = 2)
    private BigDecimal previousEmployerTds = BigDecimal.ZERO;

    @Column(name = "other_income", nullable = false, precision = 18, scale = 2)
    private BigDecimal otherIncome = BigDecimal.ZERO;

    @Column(name = "eligible_deductions", nullable = false, precision = 18, scale = 2)
    private BigDecimal eligibleDeductions = BigDecimal.ZERO;

    @Column(name = "status", nullable = false, length = 12)
    private String status = DRAFT;

    @Column(name = "remarks", length = 300)
    private String remarks;

    public boolean isInForce() {
        return isActive() && (SUBMITTED.equals(status) || VERIFIED.equals(status));
    }
}
