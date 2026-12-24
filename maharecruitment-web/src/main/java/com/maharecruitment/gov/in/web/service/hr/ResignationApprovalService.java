package com.maharecruitment.gov.in.web.service.hr;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.audit.dto.AuditRecordRequest;
import com.maharecruitment.gov.in.audit.service.AuditTrailService;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.recruitment.dto.employee.EmployeeRelievingDto;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeRelievingEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRelievingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeReportingMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.web.service.verification.AccountNotificationService;

/**
 * Reporting-authority (HOD / project manager) step of the resignation flow:
 * employee submits -> authority accepts (with last working date) or holds -> HR is told and runs exit formalities.
 */
@Service
public class ResignationApprovalService {

    public static final String SUBMITTED = "Resignation Submitted";
    public static final String ON_HOLD = "On Hold";
    public static final String ACCEPTED = "Accepted";
    private static final Set<String> PENDING = Set.of(SUBMITTED, ON_HOLD);
    private static final Set<String> VISIBLE = Set.of(SUBMITTED, ON_HOLD, ACCEPTED);

    private final EmployeeRelievingRepository relievings;
    private final EmployeeReportingMappingRepository mappings;
    private final EmployeeRepository employees;
    private final UserRepository users;
    private final AccountNotificationService notifications;
    private final AuditTrailService audit;

    public ResignationApprovalService(EmployeeRelievingRepository relievings,
            EmployeeReportingMappingRepository mappings, EmployeeRepository employees, UserRepository users,
            AccountNotificationService notifications, AuditTrailService audit) {
        this.relievings = relievings;
        this.mappings = mappings;
        this.employees = employees;
        this.users = users;
        this.notifications = notifications;
        this.audit = audit;
    }

    /** Resignations of employees reporting to this user (as HOD or as manager), newest first. */
    @Transactional(readOnly = true)
    public List<EmployeeRelievingDto> listFor(String actorEmail) {
        Set<Long> ids = reportIds(requireUser(actorEmail));
        if (ids.isEmpty()) {
            return List.of();
        }
        return relievings.findByEmployee_EmployeeIdInOrderByRelievingIdDesc(ids).stream()
                .filter(r -> "Resignation".equalsIgnoreCase(r.getReasonOfRelieving()) && VISIBLE.contains(r.getStatus()))
                .map(this::toDto).collect(Collectors.toList());
    }

    @Transactional
    public void accept(String actorEmail, Long relievingId, LocalDate lastWorkingDate, String remarks) {
        User actor = requireUser(actorEmail);
        EmployeeRelievingEntity r = loadDecidable(actor, relievingId);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        if (lastWorkingDate == null) {
            throw new IllegalArgumentException("Last working date is required to accept a resignation.");
        }
        if (lastWorkingDate.isBefore(today)) {
            throw new IllegalArgumentException("Last working date cannot be in the past.");
        }
        if (r.getResignDate() != null && lastWorkingDate.isBefore(r.getResignDate())) {
            throw new IllegalArgumentException("Last working date cannot be before the resignation date.");
        }
        apply(actor, r, ACCEPTED, lastWorkingDate, remarks);
    }

    @Transactional
    public void hold(String actorEmail, Long relievingId, String remarks) {
        User actor = requireUser(actorEmail);
        EmployeeRelievingEntity r = loadDecidable(actor, relievingId);
        if (!StringUtils.hasText(remarks)) {
            throw new IllegalArgumentException("Remarks are required to put a resignation on hold.");
        }
        apply(actor, r, ON_HOLD, null, remarks);
    }

    private void apply(User actor, EmployeeRelievingEntity r, String status, LocalDate lwd, String remarks) {
        String trimmed = StringUtils.hasText(remarks) ? remarks.trim() : null;
        if (trimmed != null && trimmed.length() > 500) {
            throw new IllegalArgumentException("Remarks can be at most 500 characters.");
        }
        r.setStatus(status);
        r.setApprovedLastWorkingDate(lwd);
        r.setAuthorityRemarks(trimmed);
        r.setAuthorityUserId(actor.getId());
        r.setAuthorityDecidedAt(LocalDateTime.now(ZoneId.of("Asia/Kolkata")));
        relievings.save(r);

        EmployeeEntity employee = r.getEmployee();
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("relievingId", r.getRelievingId());
        meta.put("status", status);
        meta.put("lastWorkingDate", lwd == null ? null : lwd.toString());
        meta.put("remarks", trimmed);
        audit.record(AuditRecordRequest.builder().moduleName("EMPLOYEE_RESIGNATION").entityType("EMPLOYEE")
                .entityId(String.valueOf(employee.getEmployeeId()))
                .actionType(ACCEPTED.equals(status) ? "RESIGNATION_ACCEPTED" : "RESIGNATION_ON_HOLD")
                .actorUserId(actor.getId()).actorLoginId(actor.getEmail()).actorName(actor.getName())
                .activitySummary("Reporting authority marked resignation as " + status).metadata(meta).build());

        for (User hr : users.findDistinctUsersByRoleNames(List.of("ROLE_HR"))) {
            if (StringUtils.hasText(hr.getEmail())) {
                notifications.sendResignationDecisionNotification(hr.getEmail(), "HR", employee.getFullName(),
                        status, lwd == null ? null : lwd.toString(), trimmed);
            }
        }
    }

    private EmployeeRelievingEntity loadDecidable(User actor, Long relievingId) {
        EmployeeRelievingEntity r = relievings.findById(relievingId)
                .orElseThrow(() -> new IllegalArgumentException("Resignation request not found."));
        if (!reportIds(actor).contains(r.getEmployee().getEmployeeId())) {
            throw new IllegalArgumentException("This resignation is not assigned to you.");
        }
        if (r.getEmployee().getUser() != null && actor.getId().equals(r.getEmployee().getUser().getId())) {
            throw new IllegalArgumentException("You cannot decide your own resignation.");
        }
        if (!PENDING.contains(r.getStatus())) {
            throw new IllegalStateException("This resignation is already " + r.getStatus() + ".");
        }
        return r;
    }

    private User requireUser(String email) {
        return users.findByEmailIgnoreCaseAndActiveTrue(email)
                .orElseThrow(() -> new IllegalArgumentException("An active account is required."));
    }

    private Set<Long> reportIds(User user) {
        Long employeeId = employees.findDetailedByUserId(user.getId()).map(EmployeeEntity::getEmployeeId).orElse(null);
        return Set.copyOf(mappings.findEmployeeIdsByAuthorityIdentity(user.getId(), employeeId));
    }

    private EmployeeRelievingDto toDto(EmployeeRelievingEntity e) {
        EmployeeRelievingDto d = new EmployeeRelievingDto();
        d.setRelievingId(e.getRelievingId());
        d.setEmployeeId(e.getEmployee().getEmployeeId());
        d.setEmployeeName(e.getEmployee().getFullName());
        d.setEmployeeCode(e.getEmployee().getEmployeeCode());
        d.setResignDate(e.getResignDate());
        d.setRequestedLastWorkingDate(e.getRequestedLastWorkingDate());
        d.setDetailedReason(e.getDetailedReason());
        d.setActiveProjectsHandover(e.getActiveProjectsHandover());
        d.setStatus(e.getStatus());
        d.setApprovedLastWorkingDate(e.getApprovedLastWorkingDate());
        d.setAuthorityRemarks(e.getAuthorityRemarks());
        d.setAuthorityDecidedAt(e.getAuthorityDecidedAt());
        return d;
    }
}
