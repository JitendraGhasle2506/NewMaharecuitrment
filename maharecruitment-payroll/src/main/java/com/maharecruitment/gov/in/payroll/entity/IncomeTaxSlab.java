package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_it_slab", indexes = @Index(name = "idx_payroll_it_slab_year", columnList = "financial_year_id"))
public class IncomeTaxSlab extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "financial_year_id", nullable = false)
    private Long financialYearId;

    @Column(name = "min_income", nullable = false, precision = 18, scale = 2)
    private BigDecimal minIncome = BigDecimal.ZERO;

    /** Empty for the top slab, which has no upper limit. */
    @Column(name = "max_income", precision = 18, scale = 2)
    private BigDecimal maxIncome;

    @Column(name = "tax_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxPercent = BigDecimal.ZERO;

    @Column(name = "effective_date")
    private LocalDate effectiveDate;
}
