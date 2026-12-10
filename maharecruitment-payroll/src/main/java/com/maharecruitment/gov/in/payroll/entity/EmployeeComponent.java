package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/**
 * A pay component given to one employee only (for example a project allowance or a recovery). It is added on top of
 * the salary structure for the months it is effective and appears only on that employee's run and payslip.
 */
@Getter
@Setter
@Entity
@Table(name = "payroll_employee_component", indexes = @Index(name = "idx_payroll_emp_comp_emp", columnList = "employee_id"))
public class EmployeeComponent extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "component_id", nullable = false)
    private PayComponent component;

    /** Full month amount. */
    @Column(name = "amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;

    /** Multiply by paid days / days in month when the employee has loss of pay. */
    @Column(name = "prorate", nullable = false)
    private boolean prorate = true;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "remarks", length = 300)
    private String remarks;
}
