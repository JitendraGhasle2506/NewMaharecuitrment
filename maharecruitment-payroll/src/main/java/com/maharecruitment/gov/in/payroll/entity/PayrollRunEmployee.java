package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "payroll_run_employee", indexes = @Index(name = "idx_payroll_run_emp_run", columnList = "run_id"))
public class PayrollRunEmployee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id", nullable = false)
    private PayrollRun run;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @Column(name = "employee_code", length = 50)
    private String employeeCode;

    @Column(name = "employee_name", length = 150)
    private String employeeName;

    @Column(name = "designation", length = 150)
    private String designation;

    @Column(name = "structure_name", length = 120)
    private String structureName;

    @Column(name = "days_in_month")
    private int daysInMonth;

    @Column(name = "present_days")
    private int presentDays;

    @Column(name = "week_off_days")
    private int weekOffDays;

    @Column(name = "holiday_days")
    private int holidayDays;

    @Column(name = "tour_days")
    private int tourDays;

    @Column(name = "comp_off_days")
    private int compOffDays;

    @Column(name = "leave_adjusted_days", precision = 8, scale = 2)
    private BigDecimal leaveAdjustedDays = BigDecimal.ZERO;

    @Column(name = "absent_days")
    private int absentDays;

    @Column(name = "lop_days", precision = 8, scale = 2)
    private BigDecimal lopDays = BigDecimal.ZERO;

    @Column(name = "paid_days", precision = 8, scale = 2)
    private BigDecimal paidDays = BigDecimal.ZERO;

    @Column(name = "gross_full", precision = 18, scale = 2)
    private BigDecimal grossFull = BigDecimal.ZERO;

    @Column(name = "gross_earned", precision = 18, scale = 2)
    private BigDecimal grossEarned = BigDecimal.ZERO;

    @Column(name = "total_deduction", precision = 18, scale = 2)
    private BigDecimal totalDeduction = BigDecimal.ZERO;

    @Column(name = "net_payable", precision = 18, scale = 2)
    private BigDecimal netPayable = BigDecimal.ZERO;

    /** OK, WARNING or ERROR. */
    @Column(name = "line_status", nullable = false, length = 10)
    private String lineStatus = "OK";

    @Column(name = "message", length = 1000)
    private String message;

    /** Optional components that were not applicable to this employee and were skipped, not treated as errors. */
    @Column(name = "skipped_components", length = 600)
    private String skippedComponents;

    @Column(name = "leave_summary", length = 300)
    private String leaveSummary;

    @OneToMany(mappedBy = "runEmployee", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("displayOrder ASC, id ASC")
    private List<PayrollRunComponent> components = new ArrayList<>();
}
