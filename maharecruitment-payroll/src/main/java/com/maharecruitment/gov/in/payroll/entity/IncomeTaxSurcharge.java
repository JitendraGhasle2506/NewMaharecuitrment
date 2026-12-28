package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Surcharge of {@code percent} when taxable income exceeds {@code thresholdIncome}; marginal relief is applied. */
@Getter
@Setter
@Entity
@Table(name = "payroll_it_surcharge", indexes = @Index(name = "idx_payroll_it_surcharge_year", columnList = "financial_year_id"))
public class IncomeTaxSurcharge extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "threshold_income", nullable = false, precision = 18, scale = 2)
    private BigDecimal thresholdIncome = BigDecimal.ZERO;

    @Column(name = "surcharge_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal surchargePercent = BigDecimal.ZERO;
}
