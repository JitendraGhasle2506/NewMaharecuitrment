package com.maharecruitment.gov.in.payroll.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Trail of every employee addition/removal and every change to a bill group. */
@Getter
@Setter
@Entity
@Table(name = "payroll_bill_group_audit", indexes = @Index(name = "idx_pbga_group", columnList = "bill_group_id"))
public class BillGroupAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bill_group_id", nullable = false)
    private Long billGroupId;

    @Column(name = "group_name", length = 120)
    private String groupName;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "employee_name", length = 150)
    private String employeeName;

    /** GROUP_CREATED, GROUP_UPDATED, GROUP_ACTIVATED, GROUP_DEACTIVATED, EMPLOYEE_ADDED, EMPLOYEE_REMOVED. */
    @Column(name = "action", nullable = false, length = 30)
    private String action;

    @Column(name = "details", length = 500)
    private String details;

    @Column(name = "acted_by", length = 100)
    private String actedBy;

    @Column(name = "acted_at", nullable = false)
    private LocalDateTime actedAt = LocalDateTime.now();
}
