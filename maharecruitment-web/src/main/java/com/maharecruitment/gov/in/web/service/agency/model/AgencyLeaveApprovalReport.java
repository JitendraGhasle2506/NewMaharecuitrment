package com.maharecruitment.gov.in.web.service.agency.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

public record AgencyLeaveApprovalReport(String agencyName, YearMonth period, List<Employee> employees) {
    public record Employee(Long id, String code, String name, String designation, String type,
            String department, List<Leave> leaves) {}
    public record Leave(Long id, String type, String category, LocalDateTime appliedAt, LocalDate from,
            LocalDate to, LocalDate compOffWorkDate, long calendarDaysInPeriod, List<Decision> decisions) {}
    public record Decision(String stage, String decision, String name, String designation,
            LocalDateTime occurredAt, String remarks, String source) {}
}
