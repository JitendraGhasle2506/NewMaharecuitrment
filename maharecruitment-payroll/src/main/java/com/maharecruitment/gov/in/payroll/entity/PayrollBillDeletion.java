package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** What was deleted or cancelled, by whom, when and why. Kept after the bill itself is gone. */
@Getter
@Setter
@Entity
@Table(name = "payroll_bill_deletion")
public class PayrollBillDeletion {

    public static final String DELETED = "DELETED";
    public static final String CANCELLED = "CANCELLED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bill_number", length = 40)
    private String billNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "bill_type", length = 20)
    private BillType billType;

    @Column(name = "year_val")
    private int year;

    @Column(name = "month_val")
    private int month;

    @Column(name = "bill_group_name", length = 120)
    private String billGroupName;

    @Column(name = "action", nullable = false, length = 20)
    private String action;

    @Column(name = "status_at_action", length = 20)
    private String statusAtAction;

    @Column(name = "employee_count")
    private int employeeCount;

    @Column(name = "gross_amount", precision = 18, scale = 2)
    private BigDecimal grossAmount = BigDecimal.ZERO;

    @Column(name = "total_deduction", precision = 18, scale = 2)
    private BigDecimal totalDeduction = BigDecimal.ZERO;

    @Column(name = "net_amount", precision = 18, scale = 2)
    private BigDecimal netAmount = BigDecimal.ZERO;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "acted_by", length = 100)
    private String actedBy;

    @Column(name = "acted_at", nullable = false)
    private LocalDateTime actedAt = LocalDateTime.now();

    /** One line per employee: code, name, gross, deduction, net. */
    @Column(name = "details", length = 19000)
    private String details;
}
