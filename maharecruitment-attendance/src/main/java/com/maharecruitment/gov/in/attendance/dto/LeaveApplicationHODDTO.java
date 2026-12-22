package com.maharecruitment.gov.in.attendance.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class LeaveApplicationHODDTO {
    private Long leaveId;
    private Long employeeId;
    private String employeeCode;
    private String employeeName;
    private String designation;
    private String hodRemarks;
    private String managerRemarks;
    private String viewerDecision;
    private String leaveType;
    private String leaveCategory;
    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate compOffWorkDate;
    private String description;
    private LocalDateTime applicationDate;
    private String status;
    private String managerApprovedByName;
    private String pendingWithName;
    private String pendingWithRole;
    private String nextApproverName;
    private boolean decisionAllowed = true;
    /** Why a visible request is view-only for the signed-in approver; null when a decision is allowed. */
    private String decisionNote;
    /** Leave balance advice, set only for MahaIT payroll employees (null otherwise). */
    private String balanceLeaveCode;
    private BigDecimal balanceAvailable;
    private BigDecimal balanceRequested;
    private BigDecimal balanceLopDays;
}
