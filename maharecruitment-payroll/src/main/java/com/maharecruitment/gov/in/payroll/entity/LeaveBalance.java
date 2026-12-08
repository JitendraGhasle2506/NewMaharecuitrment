package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_leave_balance", indexes = @Index(name = "idx_payroll_leave_bal", columnList = "employee_id,leave_type_code,year_val,month_val"))
public class LeaveBalance extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "leave_type_code", nullable = false, length = 20)
    private String leaveTypeCode;

    @Column(name = "year_val", nullable = false)
    private int year;

    @Column(name = "month_val", nullable = false)
    private int month;

    @Column(name = "opening", nullable = false, precision = 8, scale = 2)
    private BigDecimal opening = BigDecimal.ZERO;

    @Column(name = "addition", nullable = false, precision = 8, scale = 2)
    private BigDecimal addition = BigDecimal.ZERO;

    @Column(name = "adjusted", nullable = false, precision = 8, scale = 2)
    private BigDecimal adjusted = BigDecimal.ZERO;

    @Column(name = "closing", nullable = false, precision = 8, scale = 2)
    private BigDecimal closing = BigDecimal.ZERO;

    /** MANUAL (entered by HR; closing is the balance at month end) or RUN (written by a payroll run). */
    @Column(name = "source", nullable = false, length = 10)
    private String source = "MANUAL";

    @Column(name = "run_id")
    private Long runId;
}
