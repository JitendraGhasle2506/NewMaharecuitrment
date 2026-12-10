package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_structure_rule")
public class StructureRule extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "structure_id", nullable = false)
    private SalaryStructure structure;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "component_id", nullable = false)
    private PayComponent component;

    @Enumerated(EnumType.STRING)
    @Column(name = "calc_method", nullable = false, length = 30)
    private CalcMethod method = CalcMethod.FIXED;

    /** Fixed amount, the percent for PERCENT_OF_COMPONENTS, or the default for INPUT_MONTHLY. */
    @Column(name = "rule_value", precision = 18, scale = 4)
    private BigDecimal value;

    /** Comma separated component codes (or INPUT / CTC) used by PERCENT_OF_COMPONENTS and SLAB. */
    @Column(name = "base_codes", length = 300)
    private String baseCodes;

    @Column(name = "formula", length = 500)
    private String formula;

    @Column(name = "slab_group", length = 60)
    private String slabGroup;

    @Column(name = "min_amount", precision = 18, scale = 2)
    private BigDecimal minAmount;

    @Column(name = "max_amount", precision = 18, scale = 2)
    private BigDecimal maxAmount;

    /** Multiply by paid days / days in month when the amount is absolute (fixed, formula, balancing, override). */
    @Column(name = "prorate", nullable = false)
    private boolean prorate = true;

    /** HALF_UP (default), UP, DOWN, CEILING or FLOOR; blank follows the global setting. */
    @Column(name = "rounding_mode", length = 20)
    private String roundingMode;

    /** Decimal places for this component only; blank follows the global Amount decimals setting. */
    @Column(name = "rounding_scale")
    private Integer roundingScale;

    /** The rule applies to payroll months touching this period; blank means no limit. Used for policy changes. */
    @Column(name = "effective_from")
    private java.time.LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private java.time.LocalDate effectiveTo;

    @Column(name = "sequence_no", nullable = false)
    private int sequence = 10;
}
