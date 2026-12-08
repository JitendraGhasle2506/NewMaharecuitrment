package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_run", indexes = @Index(name = "idx_payroll_run_period", columnList = "year_val, month_val"))
public class PayrollRun extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "year_val", nullable = false)
    private int year;

    @Column(name = "month_val", nullable = false)
    private int month;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private RunStatus status = RunStatus.DRAFT;

    @Column(name = "days_in_month", nullable = false)
    private int daysInMonth;

    @Column(name = "employee_count", nullable = false)
    private int employeeCount;

    @Column(name = "error_count", nullable = false)
    private int errorCount;

    @Column(name = "total_gross", precision = 18, scale = 2)
    private BigDecimal totalGross = BigDecimal.ZERO;

    @Column(name = "total_net", precision = 18, scale = 2)
    private BigDecimal totalNet = BigDecimal.ZERO;

    @Column(name = "settings_snapshot", length = 1000)
    private String settingsSnapshot;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @Column(name = "generated_at")
    private LocalDateTime generatedAt;

    @Column(name = "verified_by", length = 100)
    private String verifiedBy;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "locked_by", length = 100)
    private String lockedBy;

    @Column(name = "locked_at")
    private LocalDateTime lockedAt;

    /** Null on bills created before bill types existed; read through {@link #getBillType()}. */
    @Enumerated(EnumType.STRING)
    @Column(name = "bill_type", length = 20, columnDefinition = "varchar(20) default 'REGULAR'")
    private BillType billType = BillType.REGULAR;

    @Column(name = "bill_number", length = 40)
    private String billNumber;

    /** Empty for the default regular bill, which covers every MAHAIT employee. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "bill_group_id")
    private BillGroup billGroup;

    /** Regular bill of the same month that a supplementary or arrears bill refers back to. */
    @Column(name = "reference_run_id")
    private Long referenceRunId;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    @Column(name = "cancelled_by", length = 100)
    private String cancelledBy;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    public BillType getBillType() {
        return billType == null ? BillType.REGULAR : billType;
    }
}
