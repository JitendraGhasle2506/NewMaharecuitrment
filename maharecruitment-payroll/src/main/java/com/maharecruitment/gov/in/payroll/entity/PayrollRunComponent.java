package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_run_component")
public class PayrollRunComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_employee_id", nullable = false)
    private PayrollRunEmployee runEmployee;

    /** Component master id, so month-to-month comparison does not depend on the display name. */
    @Column(name = "component_id")
    private Long componentId;

    @Column(name = "code", nullable = false, length = 40)
    private String code;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "component_type", nullable = false, length = 30)
    private ComponentType type;

    @Column(name = "display_order")
    private int displayOrder;

    @Column(name = "show_on_payslip", nullable = false)
    private boolean showOnPayslip = true;

    @Column(name = "full_amount", precision = 18, scale = 2)
    private BigDecimal fullAmount = BigDecimal.ZERO;

    @Column(name = "earned_amount", precision = 18, scale = 2)
    private BigDecimal earnedAmount = BigDecimal.ZERO;

    /** Rule used, kept so a locked month never changes when masters change. */
    @Column(name = "rule_snapshot", length = 600)
    private String ruleSnapshot;
}
