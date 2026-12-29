package com.maharecruitment.gov.in.web.service.agency.impl;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.attendance.entity.AttendanceRequestAuditLogEntity;
import com.maharecruitment.gov.in.attendance.entity.LeaveApplicationEntity;
import com.maharecruitment.gov.in.attendance.repository.AttendanceRequestAuditLogRepository;
import com.maharecruitment.gov.in.attendance.repository.LeaveApplicationRepository;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.master.entity.AgencyMaster;
import com.maharecruitment.gov.in.master.entity.AgencyStatus;
import com.maharecruitment.gov.in.master.repository.AgencyMasterRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.web.service.agency.AgencyAccessService;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport.Decision;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport.Employee;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport.Leave;

@Service
@Transactional(readOnly = true)
public class AgencyLeaveApprovalReportService {
    private final AgencyAccessService access;
    private final EmployeeRepository employees;
    private final LeaveApplicationRepository leaves;
    private final AttendanceRequestAuditLogRepository audit;
    private final UserRepository users;
    private final AgencyMasterRepository agencies;

    public record AgencyOption(Long id, String name) {}

    public AgencyLeaveApprovalReportService(AgencyAccessService access, EmployeeRepository employees,
            LeaveApplicationRepository leaves, AttendanceRequestAuditLogRepository audit, UserRepository users,
            AgencyMasterRepository agencies) {
        this.access = access;
        this.employees = employees;
        this.leaves = leaves;
        this.audit = audit;
        this.users = users;
        this.agencies = agencies;
    }

    public AgencyLeaveApprovalReport build(String email, int month, int year, Collection<Long> selection) {
        var agency = access.requireActiveAgencyContext(email);
        return buildForAgency(agency.agencyId(), agency.agencyName(), month, year, selection);
    }

    @PreAuthorize("hasAuthority('ROLE_HR')")
    public List<AgencyOption> hrAgencies() {
        return agencies.findByStatusOrderByAgencyNameAsc(AgencyStatus.ACTIVE).stream()
                .map(a -> new AgencyOption(a.getAgencyId(), a.getAgencyName())).toList();
    }

    @PreAuthorize("hasAuthority('ROLE_HR')")
    public AgencyLeaveApprovalReport hrSelectionPage(Long agencyId) {
        if (agencyId == null) return new AgencyLeaveApprovalReport("Select an agency", YearMonth.now(), List.of());
        var agency = requireReportAgency(agencyId);
        return selectionForAgency(agency.getAgencyId(), agency.getAgencyName());
    }

    @PreAuthorize("hasAuthority('ROLE_HR')")
    public AgencyLeaveApprovalReport buildForHrAgency(Long agencyId, int month, int year, Collection<Long> selection) {
        var agency = requireReportAgency(agencyId);
        return buildForAgency(agency.getAgencyId(), agency.getAgencyName(), month, year, selection);
    }

    private AgencyMaster requireReportAgency(Long agencyId) {
        if (agencyId == null || agencyId <= 0) throw new IllegalArgumentException("Select an active agency.");
        return agencies.findById(agencyId).filter(a -> a.getStatus() == AgencyStatus.ACTIVE)
                .orElseThrow(() -> new IllegalArgumentException("Select an active agency."));
    }

    private AgencyLeaveApprovalReport buildForAgency(Long agencyId, String agencyName, int month, int year, Collection<Long> selection) {
        if (month < 1 || month > 12 || year < 2020 || year > LocalDate.now().getYear() + 1
                || selection == null || selection.isEmpty()
                || selection.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("Select employees and a valid report period.");
        }
        Set<Long> ids = new LinkedHashSet<>(selection);
        YearMonth period = YearMonth.of(year, month);
        List<EmployeeEntity> scoped = employees.findActiveAgencyReportEmployees(agencyId, ids);
        Set<Long> permitted = scoped.stream().map(EmployeeEntity::getEmployeeId).collect(Collectors.toSet());
        if (!permitted.equals(ids)) {
            throw new RecruitmentNotificationException("Selection includes employees outside the selected active agency.");
        }

        List<LeaveApplicationEntity> applications = leaves.findApprovedForAgencyPeriod(
                agencyId, ids, period.atDay(1), period.atEndOfMonth());
        Map<Long, List<LeaveApplicationEntity>> byEmployee = applications.stream()
                .collect(Collectors.groupingBy(LeaveApplicationEntity::getEmployeeId));
        List<Long> leaveIds = applications.stream().map(LeaveApplicationEntity::getLeaveId).toList();
        Map<Long, List<AttendanceRequestAuditLogEntity>> events = leaveIds.isEmpty() ? Map.of() :
                audit.findByRequestTypeAndRequestIdInAndActionTypeInOrderByOccurredAtAscIdAsc(
                        "LEAVE", leaveIds, List.of("FORWARD", "APPROVE")).stream()
                        .collect(Collectors.groupingBy(AttendanceRequestAuditLogEntity::getRequestId));

        // Resolve fallbacks in bulk; audit-time snapshots remain authoritative.
        Set<Long> actors = new LinkedHashSet<>();
        for (var application : applications) {
            add(actors, application.getManagerDecisionByUserId());
            add(actors, application.getHodDecisionByUserId());
        }
        events.values().forEach(list -> list.forEach(event -> add(actors, event.getActorUserId())));
        Map<Long, User> actorUsers = new HashMap<>();
        Map<Long, String> actorDesignations = new HashMap<>();
        if (!actors.isEmpty()) {
            users.findAllById(actors).forEach(user -> actorUsers.put(user.getId(), user));
            employees.findByUser_IdIn(actors).forEach(employee -> {
                if (employee.getUser() != null && employee.getDesignation() != null) {
                    actorDesignations.put(employee.getUser().getId(), employee.getDesignation().getDesignationName());
                }
            });
        }
        List<Employee> reportEmployees = scoped.stream()
                .filter(employee -> byEmployee.containsKey(employee.getEmployeeId()))
                .map(employee -> new Employee(
                employee.getEmployeeId(), employee.getEmployeeCode(), employee.getFullName(),
                employee.getDesignation() == null ? null : employee.getDesignation().getDesignationName(),
                employee.getRecruitmentType(), department(employee),
                byEmployee.get(employee.getEmployeeId()).stream()
                        .map(leave -> toLeave(leave, period, events.getOrDefault(leave.getLeaveId(), List.of()),
                                actorUsers, actorDesignations)).toList())).toList();
        return new AgencyLeaveApprovalReport(agencyName, period, reportEmployees);
    }

    public AgencyLeaveApprovalReport selectionPage(String email) {
        var agency = access.requireActiveAgencyContext(email);
        return selectionForAgency(agency.agencyId(), agency.agencyName());
    }

    private AgencyLeaveApprovalReport selectionForAgency(Long agencyId, String agencyName) {
        var roster = employees.findActiveAgencyLeaveReportRoster(agencyId).stream()
                .map(employee -> new Employee(employee.getEmployeeId(), employee.getEmployeeCode(),
                        employee.getFullName(), employee.getDesignation() == null ? null
                                : employee.getDesignation().getDesignationName(),
                        employee.getRecruitmentType(), department(employee), List.of()))
                .toList();
        return new AgencyLeaveApprovalReport(agencyName, YearMonth.now(), roster);
    }

    private static String department(EmployeeEntity employee) {
        return employee.getDepartment() != null ? employee.getDepartment().getDepartmentName()
                : employee.getDepartmentRegistration() == null ? null : employee.getDepartmentRegistration().getDepartmentName();
    }

    private static Leave toLeave(LeaveApplicationEntity leave, YearMonth period,
            List<AttendanceRequestAuditLogEntity> events, Map<Long, User> users, Map<Long, String> designations) {
        List<Decision> decisions = new ArrayList<>();
        for (var event : events) {
            if (!Objects.equals(event.getEmployeeId(), leave.getEmployeeId())) continue;
            boolean forward = "FORWARD".equals(event.getActionType());
            String stage = "MANAGER".equals(event.getPreviousStage()) ? "Reporting / intermediate approver"
                    : "HOD".equals(event.getPreviousStage()) ? "HOD / final approver"
                    : "Approver";
            decisions.add(new Decision(stage, forward ? "Recommended / forwarded" : "Approved",
                    first(event.getActorName(), actorName(event.getActorUserId(), users)),
                    first(event.getActorDesignation(), roleLabel(event.getActorRoles()),
                            designation(event.getActorUserId(), users, designations)),
                    event.getOccurredAt(), event.getRemarks(), "Audit history"));
        }
        boolean hasForward = decisions.stream().anyMatch(d -> "Recommended / forwarded".equals(d.decision()));
        boolean hasFinal = decisions.stream().anyMatch(d -> "Approved".equals(d.decision()));
        if (!hasForward && leave.getManagerDecisionByUserId() != null && leave.getHodDecisionByUserId() != null) {
            decisions.add(0, fallback("Reporting / intermediate approver", "Recommended / forwarded",
                    leave.getManagerDecisionByUserId(), leave.getManagerRemarks(), users, designations));
        }
        if (!hasFinal) {
            Long id = leave.getHodDecisionByUserId() != null ? leave.getHodDecisionByUserId()
                    : leave.getManagerDecisionByUserId();
            decisions.add(fallback("Final approver", "Approved", id,
                    leave.getHodDecisionByUserId() != null || leave.getManagerDecisionByUserId() == null
                            ? leave.getHodRemarks() : leave.getManagerRemarks(),
                    users, designations));
        }
        LocalDate start = leave.getStartDate().isBefore(period.atDay(1)) ? period.atDay(1) : leave.getStartDate();
        LocalDate end = leave.getEndDate().isAfter(period.atEndOfMonth()) ? period.atEndOfMonth() : leave.getEndDate();
        return new Leave(leave.getLeaveId(), leave.getLeaveType(), leave.getLeaveCategory(), leave.getApplicationDate(),
                leave.getStartDate(), leave.getEndDate(), leave.getCompOffWorkDate(),
                Math.max(0, ChronoUnit.DAYS.between(start, end) + 1), List.copyOf(decisions));
    }

    private static Decision fallback(String stage, String decision, Long id, String remarks,
            Map<Long, User> users, Map<Long, String> designations) {
        return new Decision(stage, decision, actorName(id, users), designation(id, users, designations),
                null, remarks, "Legacy record; timestamp unavailable; identity from stored decision maker");
    }

    private static String actorName(Long id, Map<Long, User> users) {
        User user = id == null ? null : users.get(id);
        return user == null ? null : user.getName();
    }

    private static String designation(Long id, Map<Long, User> users, Map<Long, String> designations) {
        if (id == null) return null;
        User user = users.get(id);
        String roles = user == null ? null : user.getRoles().stream().map(role -> role.getName())
                .filter(Objects::nonNull).collect(Collectors.joining(","));
        return first(designations.get(id), roleLabel(roles));
    }

    private static String roleLabel(String roles) {
        if (!StringUtils.hasText(roles)) return null;
        String result = java.util.Arrays.stream(roles.split(",")).map(String::trim)
                .filter(role -> !role.equals("ROLE_EMPLOYEE") && !role.equals("ROLE_USER"))
                .map(role -> role.replaceFirst("^ROLE_", "")).filter(StringUtils::hasText)
                .collect(Collectors.joining(", "));
        return StringUtils.hasText(result) ? "Role: " + result : null;
    }

    private static String first(String... values) {
        for (String value : values) if (StringUtils.hasText(value)) return value;
        return null;
    }

    private static void add(Set<Long> set, Long value) { if (value != null) set.add(value); }
}
