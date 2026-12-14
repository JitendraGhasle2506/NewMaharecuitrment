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

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import com.maharecruitment.gov.in.attendance.dto.TourApplicationHODDTO;
import com.maharecruitment.gov.in.attendance.entity.TourApplicationEntity;
import com.maharecruitment.gov.in.attendance.repository.TourApplicationRepository;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.service.ReportingManagerService;

@Service
@Transactional
public class TourApplicationServiceImpl implements TourApplicationService {

    private final TourApplicationRepository tourApplicationRepository;
    private final ReportingManagerService reportingManagerService;
    private final EmployeeRepository employeeRepository;
    private final RecruitmentTypeApprovalRoutingService approvalRoutingService;
    private final UserRepository userRepository;
    private final AdditionalChargeApprovalService additionalChargeApprovals;
    private final InternalEmployeeApprovalPolicy internalApprovalPolicy;
    private final LeaveTourAuditService leaveTourAudit;

    public TourApplicationServiceImpl(
            TourApplicationRepository tourApplicationRepository,
            ReportingManagerService reportingManagerService,
            EmployeeRepository employeeRepository,
            RecruitmentTypeApprovalRoutingService approvalRoutingService,
            UserRepository userRepository, AdditionalChargeApprovalService additionalChargeApprovals,
            InternalEmployeeApprovalPolicy internalApprovalPolicy,
            LeaveTourAuditService leaveTourAudit) {
        this.tourApplicationRepository = tourApplicationRepository;
        this.reportingManagerService = reportingManagerService;
        this.employeeRepository = employeeRepository;
        this.approvalRoutingService = approvalRoutingService;
        this.userRepository = userRepository;
        this.additionalChargeApprovals = additionalChargeApprovals;
        this.internalApprovalPolicy = internalApprovalPolicy;
        this.leaveTourAudit = leaveTourAudit;
    }

    @Override
    public void saveTourApplication(TourApplicationEntity tourApplication) {
        if (tourApplication.getApplicationDate() == null) {
            tourApplication.setApplicationDate(LocalDateTime.now());
        }
        if (tourApplication.getStatus() == null) {
            tourApplication.setStatus("PENDING");
        }
        RecruitmentTypeApprovalRoutingService.ApprovalRoute route =
                approvalRoutingService.routeNewRequest(tourApplication.getEmployeeId());
        tourApplication.setApprovalStage(route.initialStage());
        tourApplication.setRemainingIntermediateApprovers(route.remainingIntermediateApprovers());
        tourApplication.setManagerApproverUserId(route.managerUserId());
        tourApplication.setHodApproverUserId(route.hodUserId());
        tourApplicationRepository.save(tourApplication);
        leaveTourAudit.tourApplied(tourApplication);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TourApplicationEntity> getTourApplicationsByEmployee(Long employeeId) {
        List<TourApplicationEntity> applications =
                tourApplicationRepository.findByEmployeeIdOrderByApplicationDateDesc(employeeId);
        populateApproverNames(applications);
        return applications;
    }

    private void populateApproverNames(List<TourApplicationEntity> applications) {
        LinkedHashSet<Long> approverIds = new LinkedHashSet<>();
        for (TourApplicationEntity application : applications) {
            if (application.getManagerApproverUserId() != null) {
                approverIds.add(application.getManagerApproverUserId());
            }
            if (application.getHodApproverUserId() != null) {
                approverIds.add(application.getHodApproverUserId());
            }
        }
        if (approverIds.isEmpty()) {
            return;
        }

        Map<Long, String> approverNames = userRepository.findAllById(approverIds).stream()
                .collect(Collectors.toMap(User::getId, this::approverDisplayName));
        for (TourApplicationEntity application : applications) {
            application.setManagerApproverName(
                    approverNames.get(application.getManagerApproverUserId()));
            application.setHodApproverName(
                    approverNames.get(application.getHodApproverUserId()));
        }
    }

    private String approverDisplayName(User user) {
        return user.getName() == null || user.getName().isBlank()
                ? "Approver"
                : user.getName().trim();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TourApplicationHODDTO> getPendingToursForHOD(Long hodUserId, String search) {
        List<Long> teamIds = teamEmployeeIds(hodUserId);
        var coverage = additionalChargeApprovals.snapshot();
        List<TourApplicationEntity> tours = tourApplicationRepository
                .findPendingForApprover(hodUserId, teamIds, "PENDING");
        tours = additionalChargePending(hodUserId, coverage, tours, teamIds, null, null);

        if (tours.isEmpty()) {
            return List.of();
        }

        return convertToHODDTO(tours, applicationEmployeeIds(tours), search,
                decisionRule(hodUserId, coverage, teamIds));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TourApplicationHODDTO> getPendingToursForHOD(
            Long hodUserId, String search, LocalDate searchDate) {
        List<Long> teamIds = teamEmployeeIds(hodUserId);
        var coverage = additionalChargeApprovals.snapshot();
        List<TourApplicationEntity> tours = tourApplicationRepository.findPendingForApproverFiltered(
                hodUserId,
                teamIds,
                searchPattern(search),
                searchDate);
        tours = additionalChargePending(hodUserId, coverage, tours, teamIds, searchPattern(search), searchDate);
        return tours.isEmpty()
                ? List.of()
                : convertToHODDTO(tours, applicationEmployeeIds(tours), null,
                        decisionRule(hodUserId, coverage, teamIds));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TourApplicationHODDTO> getProcessedToursForHOD(Long hodUserId, String search) {
        List<TourApplicationEntity> tours = tourApplicationRepository
                .findProcessedForApprover(
                        hodUserId,
                        teamEmployeeIds(hodUserId),
                        List.of("APPROVED", "REJECTED"));

        if (tours.isEmpty()) {
            return List.of();
        }

        return convertToHODDTO(tours, applicationEmployeeIds(tours), search, PROCESSED);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TourApplicationHODDTO> getProcessedToursForHOD(
            Long hodUserId, String search, LocalDate searchDate, Pageable pageable) {
        Page<TourApplicationEntity> page = tourApplicationRepository.findProcessedForApproverPage(
                hodUserId,
                teamEmployeeIds(hodUserId),
                searchPattern(search),
                searchDate,
                pageable);
        if (page.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, page.getTotalElements());
        }
        List<TourApplicationHODDTO> content = convertToHODDTO(
                page.getContent(), applicationEmployeeIds(page.getContent()), null, PROCESSED);
        return new PageImpl<>(content, pageable, page.getTotalElements());
    }

    private String searchPattern(String search) {
        return search == null || search.isBlank()
                ? null
                : "%" + search.trim().toUpperCase(Locale.ROOT) + "%";
    }

    /** Processed history carries no pending decision. */
    private static final BiFunction<TourApplicationEntity, EmployeeEntity, String> PROCESSED = (tour, employee) -> null;

    /**
     * Team members' requests are visible at every level. Returns why the actor can only view a pending
     * request, or null when the actor may decide it: staged requests stay with their stored approver and
     * internal employees' requests need an internal approver role.
     */
    private BiFunction<TourApplicationEntity, EmployeeEntity, String> decisionRule(
            Long actorUserId, AdditionalChargeApprovalService.Snapshot coverage, List<Long> teamIds) {
        boolean internalApprover = internalApprovalPolicy.hasInternalApproverRole(actorUserId);
        String internalViewOnlyReason = internalApprover ? null : internalApprovalPolicy.viewOnlyReason();
        return (tour, employee) -> {
            boolean staged = approvalRoutingService.isTwoLevelStage(tour.getApprovalStage());
            boolean authority = staged
                    ? stageAllows(coverage, actorUserId, tour)
                    : coverage.canActLegacy(actorUserId, tour.getEmployeeId(), teamIds);
            if (!authority) {
                return staged
                        ? "Awaiting the reporting "
                                + (RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(
                                        tour.getApprovalStage()) ? "manager" : "HOD")
                                + "'s decision. You can view it because the employee is in your team."
                        : "Your approval for this employee is currently handled under an additional charge.";
            }
            if (!internalApprover && internalApprovalPolicy.isInternal(employee)) {
                return internalViewOnlyReason;
            }
            return null;
        };
    }

    private boolean stageAllows(
            AdditionalChargeApprovalService.Snapshot coverage, Long actorUserId, TourApplicationEntity tour) {
        Long original = RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(tour.getApprovalStage())
                ? tour.getManagerApproverUserId() : tour.getHodApproverUserId();
        return coverage.replaces(tour.getEmployeeId(), original)
                ? coverage.canAct(actorUserId, tour.getEmployeeId(), tour.getApprovalStage(),
                        tour.getManagerApproverUserId(), tour.getHodApproverUserId())
                : approvalRoutingService.canAct(
                        actorUserId,
                        tour.getApprovalStage(),
                        tour.getManagerApproverUserId(),
                        tour.getHodApproverUserId());
    }

    private List<TourApplicationEntity> additionalChargePending(Long actor,
            AdditionalChargeApprovalService.Snapshot coverage, List<TourApplicationEntity> baseline,
            List<Long> legacyIds, String searchPattern, LocalDate searchDate) {
        if (!coverage.affects(actor)) return baseline;
        Map<Long, TourApplicationEntity> pending = new LinkedHashMap<>();
        baseline.forEach(tour -> pending.put(tour.getTourId(), tour));
        var inherited = coverage.incomingEmployeeIds(actor);
        if (!inherited.isEmpty()) {
            tourApplicationRepository.findPendingAdditionalChargeCandidates(inherited, searchPattern, searchDate)
                    .forEach(tour -> pending.putIfAbsent(tour.getTourId(), tour));
        }
        return pending.values().stream().filter(tour -> approvalRoutingService.isTwoLevelStage(tour.getApprovalStage())
                ? coverage.canAct(actor, tour.getEmployeeId(), tour.getApprovalStage(),
                        tour.getManagerApproverUserId(), tour.getHodApproverUserId())
                : coverage.canActLegacy(actor, tour.getEmployeeId(), legacyIds))
                .sorted(Comparator.comparing(TourApplicationEntity::getApplicationDate,
                        Comparator.nullsLast(Comparator.reverseOrder()))).toList();
    }

    /** Everyone below the actor at any level; a sentinel keeps the JPQL "in" clause valid when empty. */
    private List<Long> teamEmployeeIds(Long actorUserId) {
        List<Long> employeeIds = reportingManagerService.getTeamEmployeeIdsForAuthority(actorUserId);
        return employeeIds.isEmpty() ? List.of(-1L) : employeeIds;
    }

    private List<Long> applicationEmployeeIds(List<TourApplicationEntity> tours) {
        return tours.stream().map(TourApplicationEntity::getEmployeeId).distinct().toList();
    }

    private List<TourApplicationHODDTO> convertToHODDTO(List<TourApplicationEntity> tours, List<Long> employeeIds,
            String search, BiFunction<TourApplicationEntity, EmployeeEntity, String> decisionRule) {
        Map<Long, EmployeeEntity> employeeMap = employeeRepository
                .findByEmployeeIdInOrderByFullNameAscEmployeeIdAsc(employeeIds).stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, emp -> emp));
        String normalizedSearch = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<TourApplicationHODDTO> dtos = new ArrayList<>();
        for (TourApplicationEntity tour : tours) {
            EmployeeEntity emp = employeeMap.get(tour.getEmployeeId());

            // Filter by search query (Name or Designation)
            if (!normalizedSearch.isEmpty()) {
                boolean matchesName = emp != null
                        && emp.getFullName() != null
                        && emp.getFullName().toLowerCase(Locale.ROOT).contains(normalizedSearch);
                
                String designationName = (emp != null && emp.getDesignation() != null) ? emp.getDesignation().getDesignationName() : null;
                boolean matchesDesignation = designationName != null
                        && designationName.toLowerCase(Locale.ROOT).contains(normalizedSearch);
                
                if (!matchesName && !matchesDesignation) {
                    continue;
                }
            }

            TourApplicationHODDTO dto = new TourApplicationHODDTO();
            dto.setTourId(tour.getTourId());
            dto.setEmployeeId(tour.getEmployeeId());
            dto.setEmployeeCode(emp != null ? emp.getEmployeeCode() : "");
            dto.setEmployeeName(emp != null ? emp.getFullName() : "Unknown");
            
            String designationName = (emp != null && emp.getDesignation() != null) ? emp.getDesignation().getDesignationName() : "";
            dto.setDesignation(designationName);
            
            dto.setTourCategory(tour.getTourCategory());
            dto.setTimePeriod(tour.getTimePeriod());
            dto.setStartDate(tour.getStartDate());
            dto.setEndDate(tour.getEndDate());
            dto.setDescription(tour.getDescription());
            dto.setApplicationDate(tour.getApplicationDate());
            dto.setStatus(tour.getStatus());
            dto.setHodRemarks(tour.getHodRemarks());
            String decisionNote = decisionRule.apply(tour, emp);
            dto.setDecisionAllowed(decisionNote == null);
            dto.setDecisionNote(decisionNote);
            dtos.add(dto);
        }
        return dtos;
    }

    @Override
    public void updateTourStatus(Long tourId, String status, String remarks, Long actorUserId) {
        requireValidDecision(status);
        TourApplicationEntity tour = tourApplicationRepository.findByTourIdForUpdate(tourId)
                .orElseThrow(() -> new IllegalArgumentException("Tour application not found."));
        if (!"PENDING".equalsIgnoreCase(normalize(tour.getStatus()))) {
            throw new IllegalArgumentException("Only pending tour applications can be processed.");
        }
        internalApprovalPolicy.requireCanDecide(actorUserId, tour.getEmployeeId(), "tour");
        String previousStage = tour.getApprovalStage();

        if (!approvalRoutingService.isTwoLevelStage(tour.getApprovalStage())) {
            if (!additionalChargeApprovals.snapshot().canActLegacy(actorUserId, tour.getEmployeeId(),
                    reportingManagerService.getTeamEmployeeIdsForAuthority(actorUserId))) {
                throw new IllegalArgumentException("This tour application is outside your reporting authority.");
            }
            tour.setStatus(status);
            tour.setHodRemarks(remarks);
            tour.setHodDecisionByUserId(actorUserId);
        } else {
            if (!stageAllows(additionalChargeApprovals.snapshot(), actorUserId, tour)) {
                throw new IllegalArgumentException("This tour application is not pending at your approval level.");
            }
            applyStagedDecision(tour, status, remarks, actorUserId);
        }
        tourApplicationRepository.save(tour);
        leaveTourAudit.tourDecided(tour, status, previousStage, remarks, actorUserId);
    }

    private void applyStagedDecision(TourApplicationEntity tour, String status, String remarks, Long actorUserId) {
        if (RecruitmentTypeApprovalRoutingService.STAGE_MANAGER.equalsIgnoreCase(tour.getApprovalStage())) {
            tour.setManagerDecisionByUserId(actorUserId);
            tour.setManagerRemarks(remarks);
            if ("APPROVED".equalsIgnoreCase(status)) {
                var next = RecruitmentTypeApprovalRoutingService.nextIntermediateStep(
                        tour.getRemainingIntermediateApprovers());
                if (next == null) {
                    tour.setApprovalStage(RecruitmentTypeApprovalRoutingService.STAGE_HOD);
                } else {
                    tour.setManagerApproverUserId(next.approverId());
                    tour.setRemainingIntermediateApprovers(next.remaining());
                }
                return;
            }
        } else {
            tour.setHodDecisionByUserId(actorUserId);
            tour.setHodRemarks(remarks);
        }
        tour.setStatus(status);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private void requireValidDecision(String status) {
        if (!"APPROVED".equalsIgnoreCase(normalize(status))
                && !"REJECTED".equalsIgnoreCase(normalize(status))) {
            throw new IllegalArgumentException("Decision must be APPROVED or REJECTED.");
        }
    }
}
