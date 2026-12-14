package com.maharecruitment.gov.in.attendance.service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.attendance.repository.ApprovalRecruitmentTypeRuleRepository;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeReportingMappingEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeReportingMappingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

@Service
@Transactional(readOnly = true)
public class RecruitmentTypeApprovalRoutingService {

    public static final String STAGE_MANAGER = "MANAGER";
    public static final String STAGE_HOD = "HOD";

    private final JdbcTemplate jdbc;
    private final ApprovalRecruitmentTypeRuleRepository ruleRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeReportingMappingRepository mappingRepository;

    public RecruitmentTypeApprovalRoutingService(
            JdbcTemplate jdbc,
            ApprovalRecruitmentTypeRuleRepository ruleRepository,
            EmployeeRepository employeeRepository,
            EmployeeReportingMappingRepository mappingRepository) {
        this.jdbc = jdbc;
        this.ruleRepository = ruleRepository;
        this.employeeRepository = employeeRepository;
        this.mappingRepository = mappingRepository;
    }

    public ApprovalRoute routeNewRequest(Long employeeId) {
        if (employeeId == null) {
            return ApprovalRoute.legacy();
        }
        List<Long> approvers = jdbc.queryForList("""
                select approver_user_id from attendance_approval_authority
                where employee_id = ? order by approval_level desc
                """, Long.class, employeeId);
        if (approvers.size() == 1) {
            return new ApprovalRoute(STAGE_HOD, null, approvers.getFirst());
        }
        if (!approvers.isEmpty()) {
            String remaining = approvers.subList(1, approvers.size() - 1).stream()
                    .map(String::valueOf).collect(Collectors.joining(","));
            return new ApprovalRoute(STAGE_MANAGER, approvers.getFirst(), approvers.getLast(),
                    remaining.isEmpty() ? null : remaining);
        }
        if (!ruleRepository.isEnabledForEmployee(employeeId)) {
            return ApprovalRoute.legacy();
        }

        EmployeeReportingMappingEntity mapping = mappingRepository
                .findFirstByEmployeeIdOrderByMappingIdDesc(employeeId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Reporting manager and HOD must be configured before applying for leave or tour."));
        Long hodUserId = mapping.getHodUserId();
        if (hodUserId == null) {
            throw new IllegalArgumentException("Reporting HOD must be configured before applying for leave or tour.");
        }

        Long managerUserId = resolveManagerUserId(mapping.getManagerEmployeeId());
        String initialStage = managerUserId == null || Objects.equals(managerUserId, hodUserId)
                ? STAGE_HOD
                : STAGE_MANAGER;
        return new ApprovalRoute(initialStage, managerUserId, hodUserId);
    }

    static IntermediateStep nextIntermediateStep(String remaining) {
        if (remaining == null || remaining.isEmpty()) {
            return null;
        }
        String[] parts = remaining.split(",", 2);
        return new IntermediateStep(Long.valueOf(parts[0]), parts.length == 2 ? parts[1] : null);
    }

    record IntermediateStep(Long approverId, String remaining) {
    }

    public boolean canAct(
            Long actorUserId,
            String approvalStage,
            Long managerApproverUserId,
            Long hodApproverUserId) {
        if (STAGE_MANAGER.equalsIgnoreCase(approvalStage)) {
            return Objects.equals(actorUserId, managerApproverUserId);
        }
        if (STAGE_HOD.equalsIgnoreCase(approvalStage)) {
            return Objects.equals(actorUserId, hodApproverUserId);
        }
        return false;
    }

    public boolean isTwoLevelStage(String approvalStage) {
        return STAGE_MANAGER.equalsIgnoreCase(approvalStage)
                || STAGE_HOD.equalsIgnoreCase(approvalStage);
    }

    private Long resolveManagerUserId(Long managerEmployeeId) {
        if (managerEmployeeId == null) {
            return null;
        }
        return employeeRepository.findById(managerEmployeeId)
                .map(EmployeeEntity::getUser)
                .map(User::getId)
                .orElse(null);
    }

    public record ApprovalRoute(String initialStage, Long managerUserId, Long hodUserId,
            String remainingIntermediateApprovers) {

        public ApprovalRoute(String initialStage, Long managerUserId, Long hodUserId) {
            this(initialStage, managerUserId, hodUserId, null);
        }

        public static ApprovalRoute legacy() {
            return new ApprovalRoute(null, null, null);
        }

        public boolean applies() {
            return initialStage != null;
        }
    }
}
