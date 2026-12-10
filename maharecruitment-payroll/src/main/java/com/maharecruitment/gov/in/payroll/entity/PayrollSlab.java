package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_slab")
public class PayrollSlab extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "slab_group", nullable = false, length = 60)
    private String slabGroup;

    @Column(name = "from_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal fromAmount = BigDecimal.ZERO;

    /** Inclusive upper limit; empty means no upper limit. */
    @Column(name = "to_amount", precision = 18, scale = 2)
    private BigDecimal toAmount;

    @Column(name = "slab_amount", nullable = false, precision = 18, scale = 2)
    private BigDecimal amount = BigDecimal.ZERO;
}
