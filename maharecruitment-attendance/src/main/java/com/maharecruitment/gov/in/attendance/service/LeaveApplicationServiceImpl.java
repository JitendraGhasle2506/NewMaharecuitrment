package com.maharecruitment.gov.in.attendance.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.function.BiFunction;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.attendance.dto.LeaveApplicationHODDTO;
import com.maharecruitment.gov.in.attendance.entity.LeaveApplicationEntity;
import com.maharecruitment.gov.in.attendance.repository.AttendanceRegisterRepo;
import com.maharecruitment.gov.in.attendance.repository.DailyAttendanceInternalRepository;
import com.maharecruitment.gov.in.attendance.repository.LeaveApplicationRepository;
import com.maharecruitment.gov.in.attendance.repository.TourApplicationRepository;
import com.maharecruitment.gov.in.auth.entity.Role;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;

@Service
@Transactional
public class LeaveApplicationServiceImpl implements LeaveApplicationService {
    private static final List<String> ACTIVE_APPLICATION_STATUSES = List.of("PENDING", "APPROVED", "ACCEPTED");
    private static final List<String> APPROVED_APPLICATION_STATUSES = List.of("APPROVED", "ACCEPTED");

    @Autowired
    private LeaveApplicationRepository leaveApplicationRepository;

    @Autowired
    private DailyAttendanceInternalRepository dailyAttendanceInternalRepository;

    @Autowired
    private AttendanceRegisterRepo attendanceRegisterRepo;

    @Autowired
    private TourApplicationRepository tourApplicationRepository;

    @Autowired
    private ReportingManagerService reportingManagerService;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private com.maharecruitment.gov.in.recruitment.repository.EmployeeReportingMappingRepository reportingMappingRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecruitmentTypeApprovalRoutingService approvalRoutingService;

    @Autowired
    private AdditionalChargeApprovalService additionalChargeApprovals;

    @Autowired
    private InternalEmployeeApprovalPolicy internalApprovalPolicy;

    @Autowired
    private LeaveTourAuditService leaveTourAudit;

    @Override
    public void saveLeaveApplication(LeaveApplicationEntity leaveApplication) {
        prepareAndValidateLeaveApplication(leaveApplication);
        if (leaveApplication.getApplicationDate() == null) {
            leaveApplication.setApplicationDate(LocalDateTime.now());
        }
        if (leaveApplication.getStatus() == null) {
            leaveApplication.setStatus("PENDING");
        }
        initializeApprovalRoute(leaveApplication);
        leaveApplicationRepository.save(leaveApplication);
        leaveTourAudit.leaveApplied(leaveApplication);
    }

    private void initializeApprovalRoute(LeaveApplicationEntity leaveApplication) {
        RecruitmentTypeApprovalRoutingService.ApprovalRoute route =
                approvalRoutingService.routeNewRequest(leaveApplication.getEmployeeId());
        leaveApplication.setApprovalStage(route.initialStage());
        leaveApplication.setRemainingIntermediateApprovers(route.remainingIntermediateApprovers());
        leaveApplication.setManagerApproverUserId(route.managerUserId());
        leaveApplication.setHodApproverUserId(route.hodUserId());
        if (RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(route.initialStage())) {
            leaveApplication.setApprovalStage(effectiveStage(leaveApplication, additionalChargeApprovals.snapshot(),
                    null, new LinkedHashMap<>()));
        }
    }

    // Keep the assigned manager for visibility and audit. Recheck pending manager stages after role changes.
    private String effectiveStage(LeaveApplicationEntity leave, AdditionalChargeApprovalService.Snapshot coverage,
            EmployeeEntity employee, Map<Long, Boolean> roleChecks) {
        String stage = leave.getApprovalStage();
        if (!RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(stage)
                || leave.getHodApproverUserId() == null) {
            return stage;
        }
        if (employee == null) {
            employee = employeeRepository.findById(leave.getEmployeeId()).orElse(null);
        }
        if (!internalApprovalPolicy.isInternal(employee)) {
            return stage;
        }
        Long manager = coverage.effectiveApprover(leave.getEmployeeId(), leave.getManagerApproverUserId());
        return manager != null && roleChecks.computeIfAbsent(manager, internalApprovalPolicy::hasInternalApproverRole)
                ? stage : RecruitmentTypeApprovalRoutingService.STAGE_HOD;
    }

    private void prepareAndValidateLeaveApplication(LeaveApplicationEntity leaveApplication) {
        if (leaveApplication == null) {
            throw new IllegalArgumentException("Leave application details are required.");
        }
        leaveApplication.setLeaveType(trim(leaveApplication.getLeaveType()));
        leaveApplication.setLeaveCategory(trim(leaveApplication.getLeaveCategory()));
        leaveApplication.setDescription(trim(leaveApplication.getDescription()));

        if (!StringUtils.hasText(leaveApplication.getLeaveType())) {
            throw new IllegalArgumentException("Please select leave type.");
        }
        if (!StringUtils.hasText(leaveApplication.getLeaveCategory())) {
            throw new IllegalArgumentException("Please select leave category.");
        }
        if (leaveApplication.getStartDate() == null || leaveApplication.getEndDate() == null) {
            throw new IllegalArgumentException("Please select leave start date and end date.");
        }
        if (leaveApplication.getEndDate().isBefore(leaveApplication.getStartDate())) {
            throw new IllegalArgumentException("End date must be greater than or equal to start date.");
        }
        if (isCompOffLeave(leaveApplication.getLeaveType())) {
            validateCompOffRequest(leaveApplication);
        } else {
            leaveApplication.setCompOffWorkDate(null);
        }
    }

    private void validateCompOffRequest(LeaveApplicationEntity leaveApplication) {
        LocalDate compOffWorkDate = leaveApplication.getCompOffWorkDate();
        if (compOffWorkDate == null) {
            throw new IllegalArgumentException("Please select the worked date for comp-off leave.");
        }
        if (compOffWorkDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Comp-off worked date cannot be a future date.");
        }
        if (!compOffWorkDate.isBefore(leaveApplication.getStartDate())) {
            throw new IllegalArgumentException("Comp-off worked date must be before the leave start date.");
        }
        boolean alreadyUsed = leaveApplicationRepository.existsByEmployeeIdAndCompOffWorkDateAndStatusIn(
                leaveApplication.getEmployeeId(),
                compOffWorkDate,
                ACTIVE_APPLICATION_STATUSES);
        if (alreadyUsed) {
            throw new IllegalArgumentException("A pending or approved comp-off request already exists for this worked date.");
        }
        if (!isValidCompOffWorkedDate(leaveApplication.getEmployeeId(), compOffWorkDate)) {
            throw new IllegalArgumentException(
                    "Comp-off worked date is allowed only when you were present or had an approved tour on that date.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isValidCompOffWorkedDate(Long employeeId, LocalDate workedDate) {
        if (employeeId == null || workedDate == null) {
            return false;
        }
        return hasInternalPresentAttendance(employeeId, workedDate)
                || hasExternalPresentAttendance(employeeId, workedDate)
                || hasApprovedTour(employeeId, workedDate);
    }

    private boolean hasInternalPresentAttendance(Long employeeId, LocalDate workedDate) {
        return dailyAttendanceInternalRepository.findByEmployeeIdAndAttendanceDate(employeeId, workedDate)
                .map(attendance -> "PRESENT".equalsIgnoreCase(trim(attendance.getStatus()))
                        || StringUtils.hasText(attendance.getInTime())
                        || StringUtils.hasText(attendance.getOutTime()))
                .orElse(false);
    }

    private boolean hasExternalPresentAttendance(Long employeeId, LocalDate workedDate) {
        return attendanceRegisterRepo.findDayStatus(
                employeeId,
                workedDate.getMonthValue(),
                workedDate.getYear(),
                workedDate.getDayOfMonth())
                .map(this::isPresentStatus)
                .orElse(false);
    }

    private boolean hasApprovedTour(Long employeeId, LocalDate workedDate) {
        return tourApplicationRepository.existsByEmployeeIdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                employeeId,
                APPROVED_APPLICATION_STATUSES,
                workedDate,
                workedDate);
    }

    private boolean isPresentStatus(String status) {
        String normalized = normalizeStatus(status);
        return normalized.equals("P") || normalized.equals("PRESENT");
    }

    private String normalizeStatus(String status) {
        return trim(status) == null ? "" : trim(status).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private boolean isCompOffLeave(String leaveType) {
        if (!StringUtils.hasText(leaveType)) {
            return false;
        }
        String normalized = leaveType.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return normalized.equals("CO")
                || normalized.equals("COMPOFF")
                || normalized.equals("COMPOFFLEAVE")
                || normalized.equals("COMPENSATORYOFF")
                || normalized.equals("COMPENSATORYLEAVE");
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveApplicationEntity> getLeaveApplicationsByEmployee(Long employeeId) {
        List<LeaveApplicationEntity> applications =
                leaveApplicationRepository.findByEmployeeIdOrderByApplicationDateDesc(employeeId);
        populateApproverNames(applications, additionalChargeApprovals.snapshot(), true);
        return applications;
    }

    /**
     * Manager and HOD user ids a pending application waits for: the ones stored on it, or, for an application made
     * before approvers were stored, the ones in the employee's current reporting mapping. Index 0 manager, 1 HOD.
     */
    private Long[] pendingApprovers(LeaveApplicationEntity application) {
        Long manager = application.getManagerApproverUserId();
        Long hod = application.getHodApproverUserId();
        if (manager == null && hod == null && application.getEmployeeId() != null) {
            var mapping = reportingMappingRepository
                    .findFirstByEmployeeIdOrderByMappingIdDesc(application.getEmployeeId()).orElse(null);
            if (mapping != null) {
                hod = mapping.getHodUserId();
                if (mapping.getManagerEmployeeId() != null) {
                    manager = employeeRepository.findById(mapping.getManagerEmployeeId())
                            .map(EmployeeEntity::getUser).map(User::getId).orElse(null);
                }
            }
        }
        return new Long[] { manager, hod };
    }

    private void populateApproverNames(List<LeaveApplicationEntity> applications,
            AdditionalChargeApprovalService.Snapshot coverage, boolean employeeView) {
        Map<Long, Boolean> roleChecks = new LinkedHashMap<>();
        LinkedHashSet<Long> approverIds = new LinkedHashSet<>();
        Map<LeaveApplicationEntity, Long[]> pending = new java.util.IdentityHashMap<>();
        for (LeaveApplicationEntity application : applications) {
            if ("PENDING".equalsIgnoreCase(trim(application.getStatus()))) {
                if (!employeeView && application.getManagerApproverUserId() == null
                        && application.getHodApproverUserId() == null) {
                    continue;
                }
                Long[] who = pendingApprovers(application);
                who[0] = coverage.effectiveApprover(application.getEmployeeId(), who[0]);
                who[1] = coverage.effectiveApprover(application.getEmployeeId(), who[1]);
                pending.put(application, who);
                for (Long id : who) {
                    if (id != null) {
                        approverIds.add(id);
                    }
                }
            }
            if (application.getManagerApproverUserId() != null) {
                approverIds.add(application.getManagerApproverUserId());
            }
            if (application.getHodApproverUserId() != null) {
                approverIds.add(application.getHodApproverUserId());
            }
            if (application.getManagerDecisionByUserId() != null) {
                approverIds.add(application.getManagerDecisionByUserId());
            }
            if (decidedByUserId(application) != null) {
                approverIds.add(decidedByUserId(application));
            }
        }
        if (approverIds.isEmpty()) {
            return;
        }

        Map<Long, User> approvers = userRepository.findAllById(approverIds).stream()
                .collect(Collectors.toMap(User::getId, user -> user));
        Map<Long, String> designations = !employeeView ? Map.of() : employeeRepository.findByUser_IdIn(approverIds).stream()
                .filter(employee -> employee.getUser() != null
                        && employee.getDesignation() != null
                        && StringUtils.hasText(employee.getDesignation().getDesignationName()))
                .collect(Collectors.toMap(
                        employee -> employee.getUser().getId(),
                        employee -> employee.getDesignation().getDesignationName().trim(),
                        (first, second) -> first));
        for (LeaveApplicationEntity application : applications) {
            application.setManagerApproverName(
                    approverName(approvers.get(application.getManagerApproverUserId())));
            application.setHodApproverName(
                    approverName(approvers.get(application.getHodApproverUserId())));
            if (application.getManagerDecisionByUserId() != null
                    && ("PENDING".equalsIgnoreCase(application.getStatus())
                        || RecruitmentTypeApprovalRoutingService.STAGE_HOD.equalsIgnoreCase(application.getApprovalStage()))) {
                application.setManagerApprovedByName(
                        approverName(approvers.get(application.getManagerDecisionByUserId())));
            }
            Long[] who = pending.get(application);
            if (who != null) {
                boolean atManager = RecruitmentTypeApprovalRoutingService.STAGE_MANAGER
                        .equalsIgnoreCase(effectiveStage(application, coverage, null, roleChecks)) && who[0] != null;
                Long currentId = atManager ? who[0] : (who[1] != null ? who[1] : who[0]);
                User current = currentId == null ? null : approvers.get(currentId);
                if (current != null) {
                    application.setPendingWithName(approverDisplayName(current));
                    application.setPendingWithLogin(current.getEmail());
                    application.setPendingWithRole(atManager || (who[1] == null) ? "Reporting Manager" : "HOD");
                    if (atManager && who[1] != null && !who[1].equals(currentId) && approvers.get(who[1]) != null) {
                        application.setNextApproverName(approverDisplayName(approvers.get(who[1])));
                    }
                }
            }
            User decidedBy = approvers.get(decidedByUserId(application));
            if (decidedBy != null) {
                application.setDecidedByName(approverDisplayName(decidedBy));
                application.setDecidedByDesignation(
                        designations.getOrDefault(decidedBy.getId(), roleDesignation(decidedBy)));
            }
        }
    }

    // The final decision maker: the HOD for approvals, or whoever rejected (manager or HOD).
    private Long decidedByUserId(LeaveApplicationEntity leave) {
        String status = leave.getStatus() == null ? "" : leave.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!"REJECTED".equals(status) && !APPROVED_APPLICATION_STATUSES.contains(status)) {
            return null;
        }
        if (leave.getHodDecisionByUserId() != null) {
            return leave.getHodDecisionByUserId();
        }
        if (leave.getManagerDecisionByUserId() != null) {
            return leave.getManagerDecisionByUserId();
        }
        // Decided before the actor was recorded (V153). Two-level requests could then only be decided by the
        // stored approver of the current stage; legacy requests kept no approver at all.
        if (RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(leave.getApprovalStage())) {
            return leave.getManagerApproverUserId();
        }
        if (RecruitmentTypeApprovalRoutingService.STAGE_HOD.equalsIgnoreCase(leave.getApprovalStage())) {
            return leave.getHodApproverUserId();
        }
        return null;
    }

    private String approverName(User user) {
        return user == null ? null : approverDisplayName(user);
    }

    private String approverDisplayName(User user) {
        return user.getName() == null || user.getName().isBlank()
                ? "Approver"
                : user.getName().trim();
    }

    // Senior approvers (MD, COO, ...) may not have an employee record, so fall back to their role.
    private String roleDesignation(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .filter(StringUtils::hasText)
                .map(name -> name.trim().toUpperCase(Locale.ROOT))
                .filter(name -> !"ROLE_EMPLOYEE".equals(name) && !"ROLE_USER".equals(name))
                .map(name -> name.startsWith("ROLE_") ? name.substring("ROLE_".length()) : name)
                .findFirst()
                .orElse(null);
    }

    @Override
    public List<LeaveApplicationHODDTO> getPendingLeavesForHOD(Long hodUserId, String search) {
        List<Long> teamIds = teamEmployeeIds(hodUserId);
        var coverage = additionalChargeApprovals.snapshot();
        List<LeaveApplicationEntity> leaves = leaveApplicationRepository
                .findPendingForApprover(hodUserId, teamIds, "PENDING");
        leaves = additionalChargePending(hodUserId, coverage, leaves, teamIds, null, null);

        if (leaves.isEmpty()) {
            return List.of();
        }

        populateApproverNames(leaves, coverage, false);
        return convertToHODDTO(leaves, applicationEmployeeIds(leaves), search,
                hodUserId, decisionRule(hodUserId, coverage, teamIds));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeaveApplicationHODDTO> getPendingLeavesForHOD(
            Long hodUserId, String search, LocalDate searchDate) {
        List<Long> teamIds = teamEmployeeIds(hodUserId);
        var coverage = additionalChargeApprovals.snapshot();
        List<LeaveApplicationEntity> leaves = leaveApplicationRepository.findPendingForApproverFiltered(
                hodUserId,
                teamIds,
                searchPattern(search),
                searchDate);
        leaves = additionalChargePending(hodUserId, coverage, leaves, teamIds, searchPattern(search), searchDate);
        if (!leaves.isEmpty()) {
            populateApproverNames(leaves, coverage, false);
        }
        return leaves.isEmpty()
                ? List.of()
                : convertToHODDTO(leaves, applicationEmployeeIds(leaves), null,
                        hodUserId, decisionRule(hodUserId, coverage, teamIds));
    }

    @Override
    public List<LeaveApplicationHODDTO> getProcessedLeavesForHOD(Long hodUserId, String search) {
        List<LeaveApplicationEntity> leaves = leaveApplicationRepository.findProcessedForApprover(
                hodUserId,
                teamEmployeeIds(hodUserId),
                List.of("APPROVED", "REJECTED"));

        if (leaves.isEmpty()) {
            return List.of();
        }

        return historyRows(leaves, search, hodUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeaveApplicationHODDTO> getProcessedLeavesForHOD(
            Long hodUserId, String search, LocalDate searchDate, Pageable pageable) {
        Page<LeaveApplicationEntity> page = leaveApplicationRepository.findProcessedForApproverPage(
                hodUserId,
                teamEmployeeIds(hodUserId),
                searchPattern(search),
                searchDate,
                pageable);
        if (page.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, page.getTotalElements());
        }
        List<LeaveApplicationHODDTO> content = historyRows(page.getContent(), null, hodUserId);
        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    private String searchPattern(String search) {
        return StringUtils.hasText(search) ? "%" + search.trim().toUpperCase(Locale.ROOT) + "%" : null;
    }

    private List<LeaveApplicationHODDTO> historyRows(List<LeaveApplicationEntity> leaves, String search, Long actor) {
        List<LeaveApplicationEntity> pending = leaves.stream()
                .filter(leave -> "PENDING".equals(leave.getStatus())).toList();
        if (!pending.isEmpty()) {
            populateApproverNames(pending, additionalChargeApprovals.snapshot(), false);
        }
        return convertToHODDTO(leaves, applicationEmployeeIds(leaves), search, actor, PROCESSED);
    }

    private String viewerDecision(LeaveApplicationEntity leave, Long actor) {
        if (actor == null) return null;
        if (actor.equals(leave.getHodDecisionByUserId())) return leave.getStatus();
        if (!actor.equals(leave.getManagerDecisionByUserId())) return null;
        // A later HOD rejection does not undo the manager's approval.
        return "REJECTED".equals(leave.getStatus()) && leave.getHodDecisionByUserId() == null
                && !RecruitmentTypeApprovalRoutingService.STAGE_HOD.equalsIgnoreCase(leave.getApprovalStage())
                ? "REJECTED" : "APPROVED";
    }

    /** Processed history carries no pending decision. */
    private static final BiFunction<LeaveApplicationEntity, EmployeeEntity, String> PROCESSED = (leave, employee) -> null;

    /**
     * Team members' requests are visible at every level. Returns why the actor can only view a pending
     * request, or null when the actor may decide it: staged requests stay with their stored approver and
     * internal employees' requests need an internal approver role.
     */
    private BiFunction<LeaveApplicationEntity, EmployeeEntity, String> decisionRule(
            Long actorUserId, AdditionalChargeApprovalService.Snapshot coverage, List<Long> teamIds) {
        boolean internalApprover = internalApprovalPolicy.hasInternalApproverRole(actorUserId);
        String internalViewOnlyReason = internalApprover ? null : internalApprovalPolicy.viewOnlyReason();
        Map<Long, Boolean> roleChecks = new LinkedHashMap<>();
        roleChecks.put(actorUserId, internalApprover);
        return (leave, employee) -> {
            String stage = effectiveStage(leave, coverage, employee, roleChecks);
            boolean staged = approvalRoutingService.isTwoLevelStage(stage);
            boolean authority = staged
                    ? stageAllows(coverage, actorUserId, leave.getEmployeeId(), stage,
                            leave.getManagerApproverUserId(), leave.getHodApproverUserId())
                    : coverage.canActLegacy(actorUserId, leave.getEmployeeId(), teamIds);
            if (!authority) {
                return staged
                        ? "Awaiting the reporting " + stageLabel(stage)
                                + "'s decision. You can view it because the employee is in your team."
                        : "Your approval for this employee is currently handled under an additional charge.";
            }
            if (!internalApprover && internalApprovalPolicy.isInternal(employee)) {
                return internalViewOnlyReason;
            }
            return null;
        };
    }

    private static String stageLabel(String stage) {
        return RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(stage) ? "manager" : "HOD";
    }

    private List<LeaveApplicationEntity> additionalChargePending(Long actor,
            AdditionalChargeApprovalService.Snapshot coverage, List<LeaveApplicationEntity> baseline,
            List<Long> legacyIds, String searchPattern, LocalDate searchDate) {
        if (!coverage.affects(actor)) return baseline;
        Map<Long, LeaveApplicationEntity> pending = new LinkedHashMap<>();
        baseline.forEach(leave -> pending.put(leave.getLeaveId(), leave));
        var inherited = coverage.incomingEmployeeIds(actor);
        if (!inherited.isEmpty()) {
            leaveApplicationRepository.findPendingAdditionalChargeCandidates(inherited, searchPattern, searchDate)
                    .forEach(leave -> pending.putIfAbsent(leave.getLeaveId(), leave));
        }
        Map<Long, Boolean> roleChecks = new LinkedHashMap<>();
        return pending.values().stream().filter(leave -> {
            String stage = effectiveStage(leave, coverage, null, roleChecks);
            if (!approvalRoutingService.isTwoLevelStage(stage)) {
                return coverage.canActLegacy(actor, leave.getEmployeeId(), legacyIds);
            }
            return coverage.canAct(actor, leave.getEmployeeId(), stage,
                    leave.getManagerApproverUserId(), leave.getHodApproverUserId())
                    || (RecruitmentTypeApprovalRoutingService.STAGE_HOD.equalsIgnoreCase(stage)
                        && actor.equals(leave.getManagerApproverUserId())
                        && !coverage.replaces(leave.getEmployeeId(), actor)
                        && baseline.contains(leave));
        })
                .sorted(Comparator.comparing(LeaveApplicationEntity::getApplicationDate,
                        Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }

    /** Everyone below the actor at any level; a sentinel keeps the JPQL "in" clause valid when empty. */
    private List<Long> teamEmployeeIds(Long actorUserId) {
        List<Long> employeeIds = reportingManagerService.getTeamEmployeeIdsForAuthority(actorUserId);
        return employeeIds.isEmpty() ? List.of(-1L) : employeeIds;
    }

    private List<Long> applicationEmployeeIds(List<LeaveApplicationEntity> leaves) {
        return leaves.stream().map(LeaveApplicationEntity::getEmployeeId).distinct().toList();
    }

    private List<LeaveApplicationHODDTO> convertToHODDTO(List<LeaveApplicationEntity> leaves, List<Long> employeeIds,
            String search, Long actor, BiFunction<LeaveApplicationEntity, EmployeeEntity, String> decisionRule) {
        Map<Long, EmployeeEntity> employeeMap = employeeRepository.findAllById(employeeIds).stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, emp -> emp));

        List<LeaveApplicationHODDTO> dtos = new ArrayList<>();
        for (LeaveApplicationEntity leave : leaves) {
            EmployeeEntity emp = employeeMap.get(leave.getEmployeeId());
            
            // Filter by search query (Name or Designation)
            if (search != null && !search.trim().isEmpty()) {
                String query = search.toLowerCase().trim();
                boolean matchesName = emp != null && emp.getFullName() != null && emp.getFullName().toLowerCase().contains(query);
                
                String designationName = (emp != null && emp.getDesignation() != null) ? emp.getDesignation().getDesignationName() : null;
                boolean matchesDesignation = designationName != null && designationName.toLowerCase().contains(query);
                
                if (!matchesName && !matchesDesignation) {
                    continue;
                }
            }

            LeaveApplicationHODDTO dto = new LeaveApplicationHODDTO();
            dto.setLeaveId(leave.getLeaveId());
            dto.setManagerApprovedByName(leave.getManagerApprovedByName());
            dto.setPendingWithName(leave.getPendingWithName());
            dto.setPendingWithRole(leave.getPendingWithRole());
            dto.setNextApproverName(leave.getNextApproverName());
            dto.setEmployeeId(leave.getEmployeeId());
            dto.setEmployeeCode(emp != null ? emp.getEmployeeCode() : "");
            dto.setEmployeeName(emp != null ? emp.getFullName() : "Unknown");
            
            String designationName = (emp != null && emp.getDesignation() != null) ? emp.getDesignation().getDesignationName() : "";
            dto.setDesignation(designationName);
            
            dto.setLeaveType(leave.getLeaveType());
            dto.setLeaveCategory(leave.getLeaveCategory());
            dto.setStartDate(leave.getStartDate());
            dto.setEndDate(leave.getEndDate());
            dto.setCompOffWorkDate(leave.getCompOffWorkDate());
            dto.setDescription(leave.getDescription());
            dto.setApplicationDate(leave.getApplicationDate());
            dto.setStatus(leave.getStatus());
            dto.setHodRemarks(leave.getHodRemarks());
            dto.setManagerRemarks(leave.getManagerRemarks());
            dto.setViewerDecision(viewerDecision(leave, actor));
            String decisionNote = decisionRule.apply(leave, emp);
            dto.setDecisionAllowed(decisionRule != PROCESSED && decisionNote == null);
            dto.setDecisionNote(decisionNote);
            dtos.add(dto);
        }
        return dtos;
    }

    @Override
    public void updateLeaveStatus(Long leaveId, String status, String remarks, Long actorUserId) {
        requireValidDecision(status);
        LeaveApplicationEntity leave = leaveApplicationRepository.findByLeaveIdForUpdate(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Leave application not found."));
        requirePending(leave.getStatus());
        internalApprovalPolicy.requireCanDecide(actorUserId, leave.getEmployeeId(), "leave");
        String previousStage = leave.getApprovalStage();

        if (!approvalRoutingService.isTwoLevelStage(leave.getApprovalStage())) {
            requireLegacyAuthority(actorUserId, leave.getEmployeeId());
            leave.setStatus(status);
            leave.setHodRemarks(remarks);
            leave.setHodDecisionByUserId(actorUserId);
        } else {
            var coverage = additionalChargeApprovals.snapshot();
            String stage = effectiveStage(leave, coverage, null, new LinkedHashMap<>());
            if (!stageAllows(coverage, actorUserId, leave.getEmployeeId(), stage,
                    leave.getManagerApproverUserId(), leave.getHodApproverUserId())) {
                throw new IllegalArgumentException("This leave application is not pending at your approval level.");
            }
            leave.setApprovalStage(stage);
            applyStagedDecision(leave, status, remarks, actorUserId);
        }
        leaveApplicationRepository.save(leave);
        leaveTourAudit.leaveDecided(leave, status, previousStage, remarks, actorUserId);
    }

    private void applyStagedDecision(LeaveApplicationEntity leave, String status, String remarks, Long actorUserId) {
        if (RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(leave.getApprovalStage())) {
            leave.setManagerDecisionByUserId(actorUserId);
            leave.setManagerRemarks(remarks);
            if ("APPROVED".equalsIgnoreCase(status)) {
                var next = RecruitmentTypeApprovalRoutingService.nextIntermediateStep(
                        leave.getRemainingIntermediateApprovers());
                if (next == null) {
                    leave.setApprovalStage(RecruitmentTypeApprovalRoutingService.STAGE_HOD);
                } else {
                    leave.setManagerApproverUserId(next.approverId());
                    leave.setRemainingIntermediateApprovers(next.remaining());
                }
                return;
            }
        } else {
            leave.setHodDecisionByUserId(actorUserId);
            leave.setHodRemarks(remarks);
        }
        leave.setStatus(status);
    }

    private void requirePending(String status) {
        if (!"PENDING".equalsIgnoreCase(trim(status))) {
            throw new IllegalArgumentException("Only pending leave applications can be processed.");
        }
    }

    private void requireValidDecision(String status) {
        if (!"APPROVED".equalsIgnoreCase(trim(status))
                && !"REJECTED".equalsIgnoreCase(trim(status))) {
            throw new IllegalArgumentException("Decision must be APPROVED or REJECTED.");
        }
    }

    private void requireLegacyAuthority(Long actorUserId, Long employeeId) {
        if (!additionalChargeApprovals.snapshot().canActLegacy(actorUserId, employeeId,
                reportingManagerService.getTeamEmployeeIdsForAuthority(actorUserId))) {
            throw new IllegalArgumentException("This leave application is outside your reporting authority.");
        }
    }

    private boolean stageAllows(
            AdditionalChargeApprovalService.Snapshot coverage,
            Long actorUserId,
            Long employeeId,
            String stage,
            Long managerApproverUserId,
            Long hodApproverUserId) {
        Long original = RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(stage)
                ? managerApproverUserId : hodApproverUserId;
        return coverage.replaces(employeeId, original)
                ? coverage.canAct(actorUserId, employeeId, stage, managerApproverUserId, hodApproverUserId)
                : approvalRoutingService.canAct(actorUserId, stage, managerApproverUserId, hodApproverUserId);
    }

    @Override
    public void cancelLeaveApplication(Long leaveId, Long employeeId) {
        LeaveApplicationEntity leave = leaveApplicationRepository.findById(leaveId)
                .orElseThrow(() -> new IllegalArgumentException("Leave application not found."));
        if (!employeeId.equals(leave.getEmployeeId())) {
            throw new IllegalArgumentException("You are not allowed to cancel this leave application.");
        }
        if (!"PENDING".equalsIgnoreCase(trim(leave.getStatus()))) {
            throw new IllegalArgumentException("Only pending leave applications can be cancelled.");
        }
        leave.setStatus("CANCELLED");
        leave.setManagerRemarks("Cancelled by employee before approval.");
        leaveApplicationRepository.save(leave);
        leaveTourAudit.leaveCancelled(leave);
    }
}
