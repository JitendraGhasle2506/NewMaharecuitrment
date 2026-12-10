package com.maharecruitment.gov.in.payroll.entity;

import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Employee-wise membership of a bill group for a period (effective dates). */
@Getter
@Setter
@Entity
@Table(name = "payroll_bill_group_member", indexes = @Index(name = "idx_pbgm_group", columnList = "bill_group_id"))
public class BillGroupMember extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bill_group_id", nullable = false)
    private BillGroup billGroup;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    /** Last day the employee belongs to the group; empty means still a member. */
    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(name = "remarks", length = 300)
    private String remarks;
}
