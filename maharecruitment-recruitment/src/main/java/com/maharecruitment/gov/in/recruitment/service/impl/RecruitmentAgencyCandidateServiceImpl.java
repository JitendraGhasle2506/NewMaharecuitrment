package com.maharecruitment.gov.in.recruitment.service.impl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyShortlistedCandidateProjectSummaryProjection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.master.entity.ResourceLevelExperience;
import com.maharecruitment.gov.in.master.repository.ResourceLevelExperienceRepository;
import com.maharecruitment.gov.in.recruitment.entity.AgencyNotificationTrackingEntity;
import com.maharecruitment.gov.in.recruitment.entity.AgencyCandidatePreOnboardingEntity;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentDesignationVacancyEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInterviewDetailEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.AgencyNotificationTrackingRepository;
import com.maharecruitment.gov.in.recruitment.repository.AgencyCandidatePreOnboardingRepository;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentAssessmentFeedbackRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentDesignationVacancyRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInterviewDetailRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentNotificationRepository;
import com.maharecruitment.gov.in.recruitment.service.RecruitmentAgencyCandidateService;
import com.maharecruitment.gov.in.recruitment.service.RecruitmentAgencyNotificationActionService;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyShortlistedCandidateProjectView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyCandidateInterviewScheduleInput;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyCandidateSubmissionInput;
import com.maharecruitment.gov.in.recruitment.service.model.AgencySelectedCandidateProjectView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencySelectedCandidateView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyShortlistedCandidateView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencySubmittedCandidateView;

@Service
@Transactional(readOnly = true)
public class RecruitmentAgencyCandidateServiceImpl implements RecruitmentAgencyCandidateService {

    private static final int CANDIDATE_REAPPLICATION_WAIT_MONTHS = 6;
    private static final DateTimeFormatter REAPPLICATION_DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM uuuu");

    private final RecruitmentInterviewDetailRepository interviewDetailRepository;
    private final RecruitmentDesignationVacancyRepository designationVacancyRepository;
    private final RecruitmentNotificationRepository notificationRepository;
    private final AgencyNotificationTrackingRepository trackingRepository;
    private final AgencyCandidatePreOnboardingRepository preOnboardingRepository;
    private final EmployeeRepository employeeRepository;
    private final RecruitmentAssessmentFeedbackRepository assessmentFeedbackRepository;
    private final RecruitmentAgencyNotificationActionService agencyNotificationActionService;
    private final ResourceLevelExperienceRepository resourceLevelExperienceRepository;

    public RecruitmentAgencyCandidateServiceImpl(
            RecruitmentInterviewDetailRepository interviewDetailRepository,
            RecruitmentDesignationVacancyRepository designationVacancyRepository,
            RecruitmentNotificationRepository notificationRepository,
            AgencyNotificationTrackingRepository trackingRepository,
            AgencyCandidatePreOnboardingRepository preOnboardingRepository,
            EmployeeRepository employeeRepository,
            RecruitmentAssessmentFeedbackRepository assessmentFeedbackRepository,
            RecruitmentAgencyNotificationActionService agencyNotificationActionService,
            ResourceLevelExperienceRepository resourceLevelExperienceRepository) {
        this.interviewDetailRepository = interviewDetailRepository;
        this.designationVacancyRepository = designationVacancyRepository;
        this.notificationRepository = notificationRepository;
        this.trackingRepository = trackingRepository;
        this.preOnboardingRepository = preOnboardingRepository;
        this.employeeRepository = employeeRepository;
        this.assessmentFeedbackRepository = assessmentFeedbackRepository;
        this.agencyNotificationActionService = agencyNotificationActionService;
        this.resourceLevelExperienceRepository = resourceLevelExperienceRepository;
    }

    @Override
    public List<AgencySubmittedCandidateView> getSubmittedCandidates(Long recruitmentNotificationId, Long agencyId) {
        requirePositiveId(recruitmentNotificationId, "Recruitment notification id is required.");
        requirePositiveId(agencyId, "Agency id is required.");

        ensureNotificationReleasedForAgency(recruitmentNotificationId, agencyId);

        return interviewDetailRepository.findActiveCandidatesByNotificationAndAgency(recruitmentNotificationId, agencyId)
                .stream()
                .filter(candidate -> !employeeRepository
                        .existsByPreOnboardingInterviewDetailRecruitmentInterviewDetailIdAndStatusIgnoreCase(
                                candidate.getRecruitmentInterviewDetailId(),
                                "RESIGNED"))
                .map(this::toSubmittedCandidateView)
                .toList();
    }

    @Override
    public List<AgencyShortlistedCandidateProjectView> getShortlistedCandidateProjects(Long agencyId) {
        requirePositiveId(agencyId, "Agency id is required.");

        record Target(Long cell, Long project, Long unassignedNotification) {}
        var entries = interviewDetailRepository.findQualifiedForLevelTwo(agencyId);
        var levelTwoIds = entries.stream()
                .map(RecruitmentInterviewDetailRepository.LevelTwoShortlistEntry::getCandidateId).toList();
        var groups = interviewDetailRepository.findShortlistedCandidateProjectSummariesByAgency(
                        agencyId, levelTwoIds.isEmpty() ? List.of(-1L) : levelTwoIds)
                .stream().collect(Collectors.groupingBy(row -> new Target(row.getCellId(),
                        row.getCellId() == null ? row.getProjectId() : null,
                        row.getCellId() == null && row.getProjectId() == null ? row.getRecruitmentNotificationId() : null),
                        LinkedHashMap::new, Collectors.toList()));
        var qualified = entries.stream()
                .collect(Collectors.groupingBy(RecruitmentInterviewDetailRepository.LevelTwoShortlistEntry::getVacancyId));
        return groups.values().stream().map(rows -> {
            var latest = rows.get(0);
            return AgencyShortlistedCandidateProjectView.builder()
                    .levelTwoCandidates(rows.stream()
                            .flatMap(row -> qualified.getOrDefault(row.getVacancyId(), List.of()).stream())
                            .collect(Collectors.toMap(entry -> entry.getCandidateId(), entry -> entry)))
                    .recruitmentNotificationId(latest.getRecruitmentNotificationId())
                    .notificationIds(rows.stream().map(AgencyShortlistedCandidateProjectSummaryProjection::getRecruitmentNotificationId).distinct().toList())
                    .vacancies(rows)
                    .requestId(latest.getRequestId())
                    .projectName(latest.getProjectName())
                    .shortlistedCandidatesCount(rows.stream().mapToLong(row -> row.getShortlistedCandidatesCount()).sum())
                    .latestShortlistedAt(latest.getLatestShortlistedAt())
                    .build();
        })
                .toList();
    }

    @Override
    public List<AgencyShortlistedCandidateView> getShortlistedCandidates(Long agencyId) {
        requirePositiveId(agencyId, "Agency id is required.");

        return interviewDetailRepository.findAllShortlistedCandidatesByAgency(agencyId)
                .stream()
                .map(this::toShortlistedCandidateView)
                .toList();
    }

    @Override
    public Page<AgencyShortlistedCandidateView> getShortlistedCandidates(
            Long agencyId,
            List<Long> notificationIds,
            Long vacancyId,
            String stage,
            List<Long> levelTwoIds,
            String search,
            Pageable pageable) {
        requirePositiveId(agencyId, "Agency id is required.");
        if (notificationIds == null || notificationIds.isEmpty()) {
            return Page.empty();
        }

        String searchPattern = null;
        if (StringUtils.hasText(search)) {
            searchPattern = "%" + search.trim().toUpperCase() + "%";
        }

        Pageable resolvedPageable = pageable == null ? Pageable.unpaged() : pageable;
        var candidates = interviewDetailRepository.findShortlistedCandidatesByAgency(
                        agencyId,
                        notificationIds,
                        vacancyId,
                stage,
                        levelTwoIds == null || levelTwoIds.isEmpty() ? List.of(-1L) : levelTwoIds,
                        searchPattern,
                        resolvedPageable);
        var assessed = candidates.stream().filter(c -> Boolean.TRUE.equals(c.getAssessmentSubmitted()))
                .map(RecruitmentInterviewDetailEntity::getRecruitmentInterviewDetailId).toList();
        Map<Long, Boolean> reports = new HashMap<>();
        if (!assessed.isEmpty()) {
            interviewDetailRepository.findAgencyReports(agencyId, assessed)
                    .forEach(row -> reports.put(row.getCandidateId(), row.getLevelTwoAvailable()));
        }
        return candidates.map(candidate -> toShortlistedCandidateView(candidate, reports));
    }

    @Override
    public List<AgencySelectedCandidateView> getSelectedCandidates(Long agencyId) {
        requirePositiveId(agencyId, "Agency id is required.");

        List<RecruitmentInterviewDetailEntity> selectedCandidates = interviewDetailRepository.findSelectedCandidatesByAgency(agencyId);
        Map<Long, AgencyCandidatePreOnboardingEntity> preOnboardingByCandidateId = loadPreOnboardingMap(selectedCandidates);

        return selectedCandidates
                .stream()
                .map(candidate -> toSelectedCandidateView(
                        candidate,
                        preOnboardingByCandidateId.get(candidate.getRecruitmentInterviewDetailId())))
                .toList();
    }

    @Override
    public List<AgencySelectedCandidateProjectView> getSelectedCandidateProjects(Long agencyId) {
        requirePositiveId(agencyId, "Agency id is required.");

        return interviewDetailRepository.findSelectedCandidateProjectSummariesByAgency(agencyId)
                .stream()
                .map(summary -> AgencySelectedCandidateProjectView.builder()
                        .recruitmentNotificationId(summary.getRecruitmentNotificationId())
                        .requestId(summary.getRequestId())
                        .projectName(summary.getProjectName())
                        .selectedCandidatesCount(summary.getSelectedCandidatesCount() == null
                                ? 0L
                                : summary.getSelectedCandidatesCount())
                        .latestDecisionAt(summary.getLatestDecisionAt())
                        .build())
                .toList();
    }

    @Override
    public Page<AgencySelectedCandidateView> getSelectedCandidates(Long agencyId, Long recruitmentNotificationId, String search, Pageable pageable) {
        requirePositiveId(agencyId, "Agency id is required.");
        requirePositiveId(recruitmentNotificationId, "Recruitment notification id is required.");

        String searchPattern = null;
        if (StringUtils.hasText(search)) {
            searchPattern = "%" + search.trim().toUpperCase() + "%";
        }

        Pageable resolvedPageable = pageable == null ? Pageable.unpaged() : pageable;
        Page<RecruitmentInterviewDetailEntity> pagedCandidates = interviewDetailRepository
                .findSelectedCandidatesByAgencyAndNotification(agencyId, recruitmentNotificationId, searchPattern, resolvedPageable);

        Map<Long, AgencyCandidatePreOnboardingEntity> preOnboardingByCandidateId = loadPreOnboardingMap(pagedCandidates.getContent());

        return pagedCandidates.map(candidate -> toSelectedCandidateView(
                candidate,
                preOnboardingByCandidateId.get(candidate.getRecruitmentInterviewDetailId())));
    }

    @Override
    @Transactional
    public void submitCandidates(
            Long recruitmentNotificationId,
            Long agencyId,
            Long agencyUserId,
            Long designationVacancyId,
            List<AgencyCandidateSubmissionInput> candidateInputs) {
        requirePositiveId(recruitmentNotificationId, "Recruitment notification id is required.");
        requirePositiveId(agencyId, "Agency id is required.");
        requirePositiveId(agencyUserId, "Agency user id is required.");
        requirePositiveId(designationVacancyId, "Designation is required.");

        if (candidateInputs == null || candidateInputs.isEmpty()) {
            throw new RecruitmentNotificationException("At least one candidate is required.");
        }

        AgencyNotificationTrackingEntity tracking = ensureNotificationReleasedForAgency(recruitmentNotificationId, agencyId);

        RecruitmentNotificationEntity notification = notificationRepository.findByIdForUpdate(recruitmentNotificationId)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Recruitment notification not found for id: " + recruitmentNotificationId));

        if (notification.getStatus() == RecruitmentNotificationStatus.CLOSED) {
            throw new RecruitmentNotificationException("Notification is already closed.");
        }

        RecruitmentDesignationVacancyEntity designationVacancy = designationVacancyRepository
                .findByRecruitmentDesignationVacancyIdAndNotificationRecruitmentNotificationId(
                        designationVacancyId,
                        recruitmentNotificationId)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Selected designation is not part of this recruitment notification."));

        long vacancyCount = safePositive(designationVacancy.getNumberOfVacancy());
        long filledCount = employeeRepository
                .countByPreOnboardingInterviewDetailDesignationVacancyRecruitmentDesignationVacancyIdAndStatusIgnoreCase(
                        designationVacancyId,
                        "ACTIVE");
        long remainingCount = Math.max(vacancyCount - filledCount, 0L);

        if (remainingCount <= 0) {
            throw new RecruitmentNotificationException(
                    "All vacancies are already filled for this designation and level. Candidate submission is no longer allowed.");
        }

        ResourceLevelExperience levelExperience = designationVacancy.getLevelCode() == null
                ? null
                : resourceLevelExperienceRepository
                        .findByLevelCodeIgnoreCaseAndActiveFlagIgnoreCase(designationVacancy.getLevelCode(), "Y")
                        .orElse(null);

        Set<String> emailSet = new LinkedHashSet<>();
        Set<String> mobileSet = new LinkedHashSet<>();
        List<AgencyCandidateSubmissionInput> normalizedInputs = new ArrayList<>(candidateInputs.size());

        for (int index = 0; index < candidateInputs.size(); index++) {
            AgencyCandidateSubmissionInput normalizedInput = normalizeCandidateInput(candidateInputs.get(index));
            int rowNumber = index + 1;
            validateCandidateInput(normalizedInput, rowNumber, levelExperience);

            String normalizedEmail = normalizedInput.getEmail().toLowerCase(Locale.ROOT);
            if (!emailSet.add(normalizedEmail)) {
                throw new RecruitmentNotificationException("Duplicate email in row " + rowNumber + ".");
            }
            if (!mobileSet.add(normalizedInput.getMobile())) {
                throw new RecruitmentNotificationException("Duplicate mobile number in row " + rowNumber + ".");
            }
            normalizedInputs.add(normalizedInput);
        }

        List<EmployeeEntity> onboardedEmployees = employeeRepository
                .findActiveOnboardedEmployeesByEmailOrMobile(emailSet, mobileSet);
        if (!onboardedEmployees.isEmpty()) {
            EmployeeEntity onboardedEmployee = onboardedEmployees.getFirst();
            throw new RecruitmentNotificationException(
                    "Candidate " + onboardedEmployee.getEmail()
                            + " is already onboarded as an active employee and cannot apply for another post.");
        }

        LocalDateTime reappliableBefore = LocalDateTime.now().minusMonths(CANDIDATE_REAPPLICATION_WAIT_MONTHS);
        List<RecruitmentInterviewDetailEntity> recentApplications = interviewDetailRepository
                .findRecentApplications(emailSet, mobileSet, reappliableBefore);
        if (!recentApplications.isEmpty()) {
            RecruitmentInterviewDetailEntity previousApplication = recentApplications.getFirst();
            LocalDateTime reapplicationDate = previousApplication.getCreatedDateTime()
                    .plusMonths(CANDIDATE_REAPPLICATION_WAIT_MONTHS);
            throw new RecruitmentNotificationException(
                    "Candidate " + previousApplication.getCandidateEmail()
                            + " has already applied for a post. You can reapply after "
                            + reapplicationDate.format(REAPPLICATION_DATE_FORMAT) + ".");
        }

        List<RecruitmentInterviewDetailEntity> candidatesToPersist = new ArrayList<>(normalizedInputs.size());
        for (AgencyCandidateSubmissionInput normalizedInput : normalizedInputs) {
            RecruitmentInterviewDetailEntity candidateEntity = new RecruitmentInterviewDetailEntity();
            candidateEntity.setRecruitmentNotification(notification);
            candidateEntity.setAgency(tracking.getAgency());
            candidateEntity.setDesignationVacancy(designationVacancy);
            candidateEntity.setAgencyUserId(agencyUserId);
            candidateEntity.setCandidateName(normalizedInput.getCandidateName());
            candidateEntity.setCandidateEmail(normalizedInput.getEmail().toLowerCase(Locale.ROOT));
            candidateEntity.setCandidateMobile(normalizedInput.getMobile());
            candidateEntity.setCandidateEducation(normalizedInput.getCandidateEducation());
            candidateEntity.setTotalExperience(normalizedInput.getTotalExperience());
            candidateEntity.setRelevantExperience(normalizedInput.getRelevantExperience());
            candidateEntity.setCurrentCtc(normalizedInput.getCurrentCtc());
            candidateEntity.setResigned(normalizedInput.getResigned());
            candidateEntity.setLastWorkingDay(normalizedInput.getLastWorkingDay());
            candidateEntity.setJoiningTime(normalizedInput.getJoiningTime());
            candidateEntity.setResumeOriginalName(normalizedInput.getResumeOriginalName());
            candidateEntity.setResumeFilePath(normalizedInput.getResumeFilePath());
            candidateEntity.setResumeFileType(normalizedInput.getResumeFileType());
            candidateEntity.setResumeFileSize(normalizedInput.getResumeFileSize());
            candidateEntity.setCandidateStatus(RecruitmentCandidateStatus.SUBMITTED_BY_AGENCY);
            candidateEntity.setActive(true);
            candidatesToPersist.add(candidateEntity);
        }

        interviewDetailRepository.saveAll(candidatesToPersist);
        agencyNotificationActionService.submitResponse(recruitmentNotificationId, agencyId);
    }

    @Override
    @Transactional
    public void scheduleInterview(
            Long recruitmentNotificationId,
            Long recruitmentInterviewDetailId,
            Long agencyId,
            Long agencyUserId,
            AgencyCandidateInterviewScheduleInput scheduleInput) {
        requirePositiveId(recruitmentNotificationId, "Recruitment notification id is required.");
        requirePositiveId(recruitmentInterviewDetailId, "Candidate id is required.");
        requirePositiveId(agencyId, "Agency id is required.");
        requirePositiveId(agencyUserId, "Agency user id is required.");

        validateInterviewScheduleInput(scheduleInput);
        ensureNotificationReleasedForAgency(recruitmentNotificationId, agencyId);

        RecruitmentInterviewDetailEntity candidateEntity = interviewDetailRepository
                .findByRecruitmentInterviewDetailIdAndRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                        recruitmentInterviewDetailId,
                        recruitmentNotificationId,
                        agencyId)
                .orElseThrow(() -> new RecruitmentNotificationException("Candidate record not found for this notification."));

        if (candidateEntity.getCandidateStatus() != RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT
                && candidateEntity.getCandidateStatus() != RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY) {
            throw new RecruitmentNotificationException(
                    "Interview can be scheduled only for shortlisted candidates.");
        }
        if (StringUtils.hasText(candidateEntity.getFinalDecisionStatus())) {
            throw new RecruitmentNotificationException("Interview schedule cannot be modified after final department decision.");
        }
        if (Boolean.TRUE.equals(candidateEntity.getAssessmentSubmitted())) {
            throw new RecruitmentNotificationException(
                    "Interview details cannot be modified after assessment feedback is submitted.");
        }

        candidateEntity.setInterviewDateTime(scheduleInput.getInterviewDateTime());
        candidateEntity.setInterviewTimeSlot(scheduleInput.getInterviewTimeSlot());
        candidateEntity.setInterviewLink(scheduleInput.getInterviewLink());
        candidateEntity.setInterviewRemarks(scheduleInput.getInterviewRemarks());
        candidateEntity.setInterviewScheduledAt(LocalDateTime.now());
        candidateEntity.setInterviewScheduledByUserId(agencyUserId);
        candidateEntity.setCandidateStatus(RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY);
        candidateEntity.setDepartmentInterviewChangeRequested(false);
        candidateEntity.setDepartmentInterviewChangeReason(null);
        candidateEntity.setDepartmentInterviewChangeRequestedAt(null);
        candidateEntity.setDepartmentInterviewChangeRequestedByUserId(null);
        interviewDetailRepository.save(candidateEntity);
    }

    @Override
    @Transactional
    public void withdrawCandidate(
            Long recruitmentNotificationId,
            Long recruitmentInterviewDetailId,
            Long agencyId) {
        requirePositiveId(recruitmentNotificationId, "Recruitment notification id is required.");
        requirePositiveId(recruitmentInterviewDetailId, "Candidate id is required.");
        requirePositiveId(agencyId, "Agency id is required.");

        ensureNotificationReleasedForAgency(recruitmentNotificationId, agencyId);

        RecruitmentInterviewDetailEntity candidateEntity = interviewDetailRepository
                .findByRecruitmentInterviewDetailIdAndRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                        recruitmentInterviewDetailId,
                        recruitmentNotificationId,
                        agencyId)
                .orElseThrow(() -> new RecruitmentNotificationException("Candidate record not found for this notification."));
        AgencyCandidatePreOnboardingEntity preOnboarding = preOnboardingRepository
                .findByInterviewDetailRecruitmentInterviewDetailId(recruitmentInterviewDetailId)
                .orElse(null);

        if (!Boolean.TRUE.equals(candidateEntity.getActive())) {
            throw new RecruitmentNotificationException("Candidate has already been withdrawn.");
        }
        if (preOnboarding != null && preOnboarding.getOnboardedAt() != null) {
            throw new RecruitmentNotificationException("Candidate is already onboarded and cannot be withdrawn.");
        }
        if (candidateEntity.getCandidateStatus() == RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT) {
            throw new RecruitmentNotificationException("Rejected candidate cannot be withdrawn.");
        }

        candidateEntity.setActive(false);
        interviewDetailRepository.save(candidateEntity);
    }

    @Override
    @Transactional
    public void forwardInterviewRequest(
            Long recruitmentNotificationId,
            Long recruitmentInterviewDetailId,
            Long agencyId) {
        requirePositiveId(recruitmentNotificationId, "Recruitment notification id is required.");
        requirePositiveId(recruitmentInterviewDetailId, "Candidate id is required.");
        requirePositiveId(agencyId, "Agency id is required.");

        ensureNotificationReleasedForAgency(recruitmentNotificationId, agencyId);

        RecruitmentInterviewDetailEntity candidateEntity = interviewDetailRepository
                .findByRecruitmentInterviewDetailIdAndRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                        recruitmentInterviewDetailId,
                        recruitmentNotificationId,
                        agencyId)
                .orElseThrow(() -> new RecruitmentNotificationException("Candidate record not found for this notification."));

        if (candidateEntity.getCandidateStatus() != RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT) {
            throw new RecruitmentNotificationException(
                    "Interview request can only be forwarded for shortlisted candidates.");
        }
        
        String auth = candidateEntity.getInterviewAuthority();
        if (!"DEPARTMENT".equals(auth) && !"MAHAIT_HR".equals(auth)) {
            throw new RecruitmentNotificationException("Interview authority must be DEPARTMENT or MAHAIT_HR to forward.");
        }

        candidateEntity.setCandidateStatus(RecruitmentCandidateStatus.INTERVIEW_REQUEST_SENT_BY_AGENCY);
        interviewDetailRepository.save(candidateEntity);
    }

    private AgencyNotificationTrackingEntity ensureNotificationReleasedForAgency(
            Long recruitmentNotificationId,
            Long agencyId) {
        AgencyNotificationTrackingEntity tracking = trackingRepository
                .findByRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                        recruitmentNotificationId,
                        agencyId)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Notification is not released for this agency."));
        if (tracking.getRecruitmentNotification() == null
                || tracking.getRecruitmentNotification().getStatus() == RecruitmentNotificationStatus.CLOSED) {
            throw new RecruitmentNotificationException("Notification is no longer active for this agency.");
        }
        return tracking;
    }

    private AgencyCandidateSubmissionInput normalizeCandidateInput(AgencyCandidateSubmissionInput input) {
        if (input == null) {
            return AgencyCandidateSubmissionInput.builder().build();
        }

        String normalizedName = trim(input.getCandidateName());
        String normalizedEmail = trim(input.getEmail());
        String normalizedMobile = trim(input.getMobile());
        String normalizedEducation = trim(input.getCandidateEducation());
        String normalizedJoiningTime = trim(input.getJoiningTime());
        String normalizedResumeName = trim(input.getResumeOriginalName());
        String normalizedResumePath = trim(input.getResumeFilePath());
        String normalizedResumeType = trim(input.getResumeFileType());

        return AgencyCandidateSubmissionInput.builder()
                .candidateName(normalizedName)
                .email(normalizedEmail)
                .mobile(normalizedMobile)
                .candidateEducation(normalizedEducation)
                .totalExperience(input.getTotalExperience())
                .relevantExperience(input.getRelevantExperience())
                .currentCtc(input.getCurrentCtc())
                .resigned(Boolean.TRUE.equals(input.getResigned()))
                .lastWorkingDay(Boolean.TRUE.equals(input.getResigned()) ? input.getLastWorkingDay() : null)
                .joiningTime(normalizedJoiningTime)
                .resumeOriginalName(normalizedResumeName)
                .resumeFilePath(normalizedResumePath)
                .resumeFileType(normalizedResumeType)
                .resumeFileSize(input.getResumeFileSize())
                .build();
    }

    private void validateCandidateInput(
            AgencyCandidateSubmissionInput input,
            int rowNumber,
            ResourceLevelExperience levelExperience) {
        if (!StringUtils.hasText(input.getCandidateName())) {
            throw new RecruitmentNotificationException("Candidate name is required in row " + rowNumber + ".");
        }
        if (!StringUtils.hasText(input.getEmail())) {
            throw new RecruitmentNotificationException("Candidate email is required in row " + rowNumber + ".");
        }
        if (!input.getEmail().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new RecruitmentNotificationException("Invalid candidate email in row " + rowNumber + ".");
        }
        if (!StringUtils.hasText(input.getMobile())) {
            throw new RecruitmentNotificationException("Candidate mobile is required in row " + rowNumber + ".");
        }
        if (!input.getMobile().matches("^[0-9]{10}$")) {
            throw new RecruitmentNotificationException(
                    "Candidate mobile must be 10 digits in row " + rowNumber + ".");
        }
        if (!StringUtils.hasText(input.getCandidateEducation())) {
            throw new RecruitmentNotificationException("Candidate qualification is required in row " + rowNumber + ".");
        }
        if (input.getTotalExperience() == null || input.getTotalExperience().compareTo(BigDecimal.ZERO) < 0) {
            throw new RecruitmentNotificationException("Total experience is invalid in row " + rowNumber + ".");
        }
        if (input.getRelevantExperience() == null || input.getRelevantExperience().compareTo(BigDecimal.ZERO) < 0) {
            throw new RecruitmentNotificationException("Relevant experience is invalid in row " + rowNumber + ".");
        }
        if (input.getRelevantExperience().compareTo(input.getTotalExperience()) > 0) {
            throw new RecruitmentNotificationException(
                    "Relevant experience cannot be greater than total experience in row " + rowNumber + ".");
        }
        if (input.getCurrentCtc() == null || input.getCurrentCtc().compareTo(BigDecimal.ZERO) < 0) {
            throw new RecruitmentNotificationException("Current CTC is invalid in row " + rowNumber + ".");
        }
        if (input.getResigned() == null) {
            throw new RecruitmentNotificationException(
                    "Candidate resignation status is required in row " + rowNumber + ".");
        }
        if (Boolean.TRUE.equals(input.getResigned()) && input.getLastWorkingDay() == null) {
            throw new RecruitmentNotificationException(
                    "Last working day is required for a resigned candidate in row " + rowNumber + ".");
        }
        if (levelExperience != null && levelExperience.getMinExperience() != null
                && input.getTotalExperience().compareTo(levelExperience.getMinExperience()) < 0) {
            throw new RecruitmentNotificationException(
                    "Total experience must be at least "
                            + levelExperience.getMinExperience().stripTrailingZeros().toPlainString()
                            + " year(s) in row " + rowNumber + ".");
        }
        if (!StringUtils.hasText(input.getJoiningTime())) {
            throw new RecruitmentNotificationException("Joining time is required in row " + rowNumber + ".");
        }
        if (!StringUtils.hasText(input.getResumeFilePath()) || !StringUtils.hasText(input.getResumeOriginalName())) {
            throw new RecruitmentNotificationException("Resume file is required in row " + rowNumber + ".");
        }
    }

    private void validateInterviewScheduleInput(AgencyCandidateInterviewScheduleInput scheduleInput) {
        if (scheduleInput == null) {
            throw new RecruitmentNotificationException("Interview schedule details are required.");
        }
        if (scheduleInput.getInterviewDateTime() == null) {
            throw new RecruitmentNotificationException("Interview date and time are required.");
        }
        if (scheduleInput.getInterviewDateTime().isBefore(LocalDateTime.now().minusMinutes(1))) {
            throw new RecruitmentNotificationException("Interview date and time must be in the future.");
        }
        if (!StringUtils.hasText(scheduleInput.getInterviewTimeSlot())) {
            throw new RecruitmentNotificationException("Interview time slot is required.");
        }
    }

    private AgencySubmittedCandidateView toSubmittedCandidateView(RecruitmentInterviewDetailEntity candidate) {
        String designationName = candidate.getDesignationVacancy() != null
                && candidate.getDesignationVacancy().getDesignationMst() != null
                        ? candidate.getDesignationVacancy().getDesignationMst().getDesignationName()
                        : "-";

        return AgencySubmittedCandidateView.builder()
                .recruitmentInterviewDetailId(candidate.getRecruitmentInterviewDetailId())
                .candidateName(candidate.getCandidateName())
                .candidateEmail(candidate.getCandidateEmail())
                .candidateMobile(candidate.getCandidateMobile())
                .candidateEducation(candidate.getCandidateEducation())
                .totalExperience(candidate.getTotalExperience())
                .relevantExperience(candidate.getRelevantExperience())
                .currentCtc(candidate.getCurrentCtc())
                .resigned(candidate.getResigned())
                .lastWorkingDay(candidate.getLastWorkingDay())
                .joiningTime(candidate.getJoiningTime())
                .tentativeJoiningDate(candidate.getTentativeJoiningDate())
                .vacancyId(candidate.getDesignationVacancy().getRecruitmentDesignationVacancyId())
                .designationName(designationName)
                .levelCode(candidate.getDesignationVacancy().getLevelCode())
                .candidateStatus(candidate.getCandidateStatus())
                .interviewAuthority(candidate.getInterviewAuthority())
                .resumeOriginalName(candidate.getResumeOriginalName())
                .resumeFilePath(candidate.getResumeFilePath())
                .interviewDateTime(candidate.getInterviewDateTime())
                .interviewTimeSlot(candidate.getInterviewTimeSlot())
                .interviewLink(candidate.getInterviewLink())
                .interviewChangeRequested(candidate.getDepartmentInterviewChangeRequested())
                .interviewChangeReason(candidate.getDepartmentInterviewChangeReason())
                .interviewChangeRequestedAt(candidate.getDepartmentInterviewChangeRequestedAt())
                .assessmentSubmitted(candidate.getAssessmentSubmitted())
                .finalDecisionStatus(candidate.getFinalDecisionStatus())
                .finalDecisionRemarks(candidate.getFinalDecisionRemarks())
                .finalDecisionAt(candidate.getFinalDecisionAt())
                .createdDateTime(candidate.getCreatedDateTime())
                .withdrawAllowed(isWithdrawAllowed(candidate))
                .build();
    }

    private Map<Long, AgencyCandidatePreOnboardingEntity> loadPreOnboardingMap(
            List<RecruitmentInterviewDetailEntity> candidates) {
        Map<Long, AgencyCandidatePreOnboardingEntity> preOnboardingByCandidateId = new HashMap<>();
        if (candidates == null || candidates.isEmpty()) {
            return preOnboardingByCandidateId;
        }

        List<Long> candidateIds = candidates.stream()
                .map(RecruitmentInterviewDetailEntity::getRecruitmentInterviewDetailId)
                .toList();

        preOnboardingRepository.findByInterviewDetailIds(candidateIds)
                .forEach(preOnboarding -> preOnboardingByCandidateId.put(
                        preOnboarding.getInterviewDetail().getRecruitmentInterviewDetailId(),
                        preOnboarding));

        return preOnboardingByCandidateId;
    }

    private AgencySelectedCandidateView toSelectedCandidateView(
            RecruitmentInterviewDetailEntity candidate,
            AgencyCandidatePreOnboardingEntity preOnboarding) {
        String designationName = candidate.getDesignationVacancy() != null
                && candidate.getDesignationVacancy().getDesignationMst() != null
                        ? candidate.getDesignationVacancy().getDesignationMst().getDesignationName()
                        : "-";

        return AgencySelectedCandidateView.builder()
                .recruitmentNotificationId(candidate.getRecruitmentNotification() != null
                        ? candidate.getRecruitmentNotification().getRecruitmentNotificationId()
                        : null)
                .requestId(candidate.getRecruitmentNotification() != null
                        ? candidate.getRecruitmentNotification().getRequestId()
                        : null)
                .projectName(candidate.getRecruitmentNotification() != null ? java.util.Objects.toString(candidate.getRecruitmentNotification().getVacancyTargetName(), "-") : "-")
                .recruitmentInterviewDetailId(candidate.getRecruitmentInterviewDetailId())
                .candidateName(candidate.getCandidateName())
                .candidateEmail(candidate.getCandidateEmail())
                .candidateMobile(candidate.getCandidateMobile())
                .designationName(designationName)
                .levelCode(candidate.getDesignationVacancy() != null ? candidate.getDesignationVacancy().getLevelCode() : null)
                .totalExperience(candidate.getTotalExperience())
                .relevantExperience(candidate.getRelevantExperience())
                .joiningTime(candidate.getJoiningTime())
                .resumeFilePath(candidate.getResumeFilePath())
                .interviewDateTime(candidate.getInterviewDateTime())
                .interviewTimeSlot(candidate.getInterviewTimeSlot())
                .interviewLink(candidate.getInterviewLink())
                .finalDecisionAt(candidate.getFinalDecisionAt())
                .finalDecisionRemarks(candidate.getFinalDecisionRemarks())
                .preOnboardingCompleted(preOnboarding != null)
                .preOnboardingSubmittedAt(preOnboarding != null ? preOnboarding.getSubmittedAt() : null)
                .withdrawAllowed(isWithdrawAllowed(candidate, preOnboarding))
                .build();
    }

    private AgencyShortlistedCandidateView toShortlistedCandidateView(RecruitmentInterviewDetailEntity candidate) {
        return toShortlistedCandidateView(candidate, Map.of());
    }

    private AgencyShortlistedCandidateView toShortlistedCandidateView(
            RecruitmentInterviewDetailEntity candidate, Map<Long, Boolean> reports) {
        String designationName = candidate.getDesignationVacancy() != null
                && candidate.getDesignationVacancy().getDesignationMst() != null
                        ? candidate.getDesignationVacancy().getDesignationMst().getDesignationName()
                        : "-";

        return AgencyShortlistedCandidateView.builder()
                .levelOneReportAvailable(reports.containsKey(candidate.getRecruitmentInterviewDetailId()))
                .levelTwoReportAvailable(Boolean.TRUE.equals(reports.get(candidate.getRecruitmentInterviewDetailId())))
                .recruitmentNotificationId(candidate.getRecruitmentNotification() != null
                        ? candidate.getRecruitmentNotification().getRecruitmentNotificationId()
                        : null)
                .requestId(candidate.getRecruitmentNotification() != null
                        ? candidate.getRecruitmentNotification().getRequestId()
                        : null)
                .projectName(candidate.getRecruitmentNotification() != null ? java.util.Objects.toString(candidate.getRecruitmentNotification().getVacancyTargetName(), "-") : "-")
                .recruitmentInterviewDetailId(candidate.getRecruitmentInterviewDetailId())
                .candidateName(candidate.getCandidateName())
                .candidateEmail(candidate.getCandidateEmail())
                .candidateMobile(candidate.getCandidateMobile())
                .designationName(designationName)
                .levelCode(candidate.getDesignationVacancy() != null ? candidate.getDesignationVacancy().getLevelCode() : null)
                .totalExperience(candidate.getTotalExperience())
                .relevantExperience(candidate.getRelevantExperience())
                .joiningTime(candidate.getJoiningTime())
                .resumeFilePath(candidate.getResumeFilePath())
                .finalDecisionStatus(candidate.getFinalDecisionStatus())
                .candidateStatus(candidate.getCandidateStatus())
                .departmentShortlistedAt(candidate.getDepartmentShortlistedAt())
                .departmentShortlistRemarks(candidate.getDepartmentShortlistRemarks())
                .interviewDateTime(candidate.getInterviewDateTime())
                .interviewTimeSlot(candidate.getInterviewTimeSlot())
                .interviewLink(candidate.getInterviewLink())
                .interviewRemarks(candidate.getInterviewRemarks())
                .assessmentSubmitted(candidate.getAssessmentSubmitted())
                .build();
    }

    private void requirePositiveId(Long value, String message) {
        if (value == null || value < 1) {
            throw new RecruitmentNotificationException(message);
        }
    }

    private boolean isWithdrawAllowed(RecruitmentInterviewDetailEntity candidate) {
        AgencyCandidatePreOnboardingEntity preOnboarding = candidate == null
                ? null
                : preOnboardingRepository.findByInterviewDetailRecruitmentInterviewDetailId(
                        candidate.getRecruitmentInterviewDetailId()).orElse(null);
        return isWithdrawAllowed(candidate, preOnboarding);
    }

    private boolean isWithdrawAllowed(
            RecruitmentInterviewDetailEntity candidate,
            AgencyCandidatePreOnboardingEntity preOnboarding) {
        return candidate != null
                && Boolean.TRUE.equals(candidate.getActive())
                && candidate.getCandidateStatus() != RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT
                && (preOnboarding == null || preOnboarding.getOnboardedAt() == null);
    }

    private long safePositive(Long value) {
        return value == null || value < 0 ? 0L : value;
    }

    private String trim(String value) {
        return StringUtils.hasText(value) ? value.trim() : value;
    }
}
