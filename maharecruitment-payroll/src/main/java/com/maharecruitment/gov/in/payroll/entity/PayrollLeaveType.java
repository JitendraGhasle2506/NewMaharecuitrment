package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_leave_type")
public class PayrollLeaveType extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, unique = true, length = 20)
    private String code;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** Comma separated leave type texts from leave_application that map to this type. */
    @Column(name = "aliases", length = 300)
    private String aliases;

    /** Leave of this type is paid. */
    @Column(name = "paid", nullable = false)
    private boolean paid = true;

    /** Each day is taken from the balance; a day without balance becomes LOP. */
    @Column(name = "deducts_balance", nullable = false)
    private boolean deductsBalance = true;

    /** A lower number is used first when leave is adjusted automatically. */
    @Column(name = "balance_priority", nullable = false)
    private int priority = 10;
}
