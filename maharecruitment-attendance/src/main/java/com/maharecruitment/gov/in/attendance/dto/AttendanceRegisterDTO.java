package com.maharecruitment.gov.in.attendance.dto;


import java.util.List;

import lombok.Data;


@Data
public class AttendanceRegisterDTO {

    private Long empId;
    private String orgId;

    // Employee Details
    private String name;
    private String designation;
    private String email;
    private String aadhaarNumber;
    private String mobile;
    private String requestId;
    // Organization Details
    private String organization;
    private String division;
    private String officeLocation;
    private String address;
    private String employeeCode;
    private String joiningDate;
    private String level;
    private String projectName;
    private String reportingHOD;
    private String reportingManager;
    /** Attendance approvers from attendance_approval_authority, ordered by approval level. */
    private List<String> attendanceApprovers = new java.util.ArrayList<>();
    private AttendanceLocationDTO primaryLocation;
    private List<AttendanceLocationDTO> secondaryLocations = List.of();
    private List<AttendanceLocationDTO> allMappedLocations = List.of();

    // Attendance Filters
    private String dateRange;   // Month-Year (02-2026)

    // Today's Activity
    private String inTime;
    private String outTime;
    private String avgResponseTime;
  
    private String todayInTime;
    private String todayOutTime;
    private String todayStatus;
    private List<AttendanceDayDTO> attendanceDays;
    private List<AttendanceDayDTO> presentDays;
    private Double maxOutHour;
    private Long userId;
    private Integer daysInMonth;

    // Attendance Counts
    private long totalPresent;
    private long totalAbsent;
    private long totalLeave;
    private long totalCompOff;
    private long totalHoliday;
    private long totalWeekOff;
    private long payableDays;

    public long getTotalAbsentWithApprovedLeave() {
        return totalAbsent + totalLeave;
    }
}
