package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** A bank in which employee salary accounts are held (State Bank of India, HDFC Bank ...). */
@Getter
@Setter
@Entity
@Table(name = "payroll_bank", uniqueConstraints = @UniqueConstraint(columnNames = "name"))
public class PayrollBank extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    /** Short code printed on bank advices, for example SBIN. */
    @Column(name = "short_code", length = 20)
    private String shortCode;
}
