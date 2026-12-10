package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_leave_policy")
public class LeavePolicy extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "leave_type_code", nullable = false, length = 20)
    private String leaveTypeCode;

    /** MONTHLY credits every run month; YEARLY credits in the credit month. */
    @Column(name = "frequency", nullable = false, length = 10)
    private String frequency = "MONTHLY";

    @Column(name = "credit_month")
    private Integer creditMonth;

    @Column(name = "credit_days", nullable = false, precision = 8, scale = 2)
    private BigDecimal creditDays = BigDecimal.ZERO;

    @Column(name = "max_balance", precision = 8, scale = 2)
    private BigDecimal maxBalance;
}
