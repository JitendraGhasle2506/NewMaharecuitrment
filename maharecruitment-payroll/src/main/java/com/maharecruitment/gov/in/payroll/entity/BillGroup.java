package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** A named set of employees that is billed together, for example "Regular Bill" or "Arrears Bill". */
@Getter
@Setter
@Entity
@Table(name = "payroll_bill_group", uniqueConstraints = @UniqueConstraint(columnNames = "name"))
public class BillGroup extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "bill_type", nullable = false, length = 20)
    private BillType billType = BillType.REGULAR;

    @Column(name = "description", length = 300)
    private String description;
}
