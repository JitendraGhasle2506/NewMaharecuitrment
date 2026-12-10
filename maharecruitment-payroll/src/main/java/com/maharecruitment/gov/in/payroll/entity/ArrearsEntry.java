package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Arrears owed to an employee for earlier months of one component, paid through an Arrears bill once approved. */
@Getter
@Setter
@Entity
@Table(name = "payroll_arrears", indexes = @Index(name = "idx_parrears_emp", columnList = "employee_id"))
public class ArrearsEntry extends PayrollBaseEntity {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "component_id", nullable = false)
    private PayComponent component;

    /** First day of the first month the arrears cover. */
    @Column(name = "period_from", nullable = false)
    private LocalDate periodFrom;

    /** First day of the last month the arrears cover. */
    @Column(name = "period_to", nullable = false)
    private LocalDate periodTo;

    @Column(name = "months", nullable = false)
    private int months;

    @Column(name = "monthly_difference", precision = 18, scale = 2, nullable = false)
    private BigDecimal monthlyDifference = BigDecimal.ZERO;

    @Column(name = "amount", precision = 18, scale = 2, nullable = false)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(name = "calc_details", length = 400)
    private String calcDetails;

    @Column(name = "reason", length = 300)
    private String reason;

    @Column(name = "status", nullable = false, length = 20)
    private String status = PENDING;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    /** The Arrears bill that pays this entry; empty until one is generated. Guards against paying twice. */
    @Column(name = "paid_run_id")
    private Long paidRunId;
}
