package com.maharecruitment.gov.in.recruitment.service.impl;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentAssessmentFeedbackEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInterviewDetailEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInternalLevelTwoScheduleEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInternalLevelTwoFeedbackEntity;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentAssessmentFeedbackRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInterviewDetailRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInternalLevelTwoFeedbackRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInternalLevelTwoScheduleRepository;
import com.maharecruitment.gov.in.recruitment.service.RecruitmentAgencyInternalAssessmentService;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyCandidateInterviewScheduleInput;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyInternalAssessmentCandidateView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyInternalAssessmentDetailView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyInternalAssessmentProjectView;
import com.maharecruitment.gov.in.recruitment.service.model.DepartmentInterviewAssessmentView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyAssessmentView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyConsolidatedAssessmentView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoEligibility;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoWorkflowStatus;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoWorkflowStatusResolver;

@Service
@Transactional(readOnly = true)
public class RecruitmentAgencyInternalAssessmentServiceImpl implements RecruitmentAgencyInternalAssessmentService {

    private final RecruitmentInterviewDetailRepository interviewDetailRepository;
    private final RecruitmentAssessmentFeedbackRepository assessmentFeedbackRepository;
    private final RecruitmentInternalLevelTwoFeedbackRepository levelTwoFeedbackRepository;
    private final RecruitmentInternalLevelTwoScheduleRepository levelTwoScheduleRepository;
    private final UserRepository userRepository;
    private final com.maharecruitment.gov.in.recruitment.service.InternalVacancyAssessmentService internalVacancyAssessmentService;

    public RecruitmentAgencyInternalAssessmentServiceImpl(
            RecruitmentInterviewDetailRepository interviewDetailRepository,
            RecruitmentAssessmentFeedbackRepository assessmentFeedbackRepository,
            RecruitmentInternalLevelTwoFeedbackRepository levelTwoFeedbackRepository,
            RecruitmentInternalLevelTwoScheduleRepository levelTwoScheduleRepository,
            UserRepository userRepository,
            com.maharecruitment.gov.in.recruitment.service.InternalVacancyAssessmentService internalVacancyAssessmentService) {
        this.interviewDetailRepository = interviewDetailRepository;
        this.assessmentFeedbackRepository = assessmentFeedbackRepository;
        this.levelTwoFeedbackRepository = levelTwoFeedbackRepository;
        this.levelTwoScheduleRepository = levelTwoScheduleRepository;
        this.userRepository = userRepository;
        this.internalVacancyAssessmentService = internalVacancyAssessmentService;
    }

    @Override
    public List<AgencyInternalAssessmentProjectView> getAssessmentSubmittedProjects(Long agencyId) {
        requirePositiveId(agencyId, "Agency is required.");
        List<RecruitmentInterviewDetailEntity> candidates = interviewDetailRepository
                .findInternalAssessmentSubmittedCandidatesByAgency(agencyId);
        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<Long, RecruitmentAssessmentFeedbackEntity> assessmentMap = loadAssessmentMap(candidates);

        return candidates.stream()
                .collect(Collectors.groupingBy(
                        candidate -> candidate.getRecruitmentNotification().getRecruitmentNotificationId(),
                        LinkedHashMap::new,
                        Collectors.toList()))
                .values()
                .stream()
                .map(groupedCandidates -> toProjectView(groupedCandidates, assessmentMap))
                .sorted(Comparator.comparing(
                        AgencyInternalAssessmentProjectView::getLatestAssessmentSubmittedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @Override
    public List<AgencyInternalAssessmentCandidateView> getAssessmentSubmittedCandidates(
            Long agencyId,
            Long recruitmentNotificationId) {
        requirePositiveId(agencyId, "Agency is required.");
        requirePositiveId(recruitmentNotificationId, "Request selection is required.");

        List<RecruitmentInterviewDetailEntity> candidates = interviewDetailRepository
                .findInternalAssessmentSubmittedCandidatesByAgencyAndNotification(agencyId, recruitmentNotificationId);
        if (candidates.isEmpty()) {
            return List.of();
        }

        Map<Long, RecruitmentAssessmentFeedbackEntity> assessmentMap = loadAssessmentMap(candidates);
        Map<Long, RecruitmentInternalLevelTwoScheduleEntity> scheduleMap = loadLevelTwoScheduleMap(candidates);
        Map<Long, Integer> feedbackCountMap = loadLevelTwoFeedbackCountMap(candidates);
        Map<Long, String> interviewerNameMap = loadInterviewerNameMap(assessmentMap.values());

        return candidates.stream()
                .map(candidate -> toCandidateView(
                        candidate,
                        assessmentMap.get(candidate.getRecruitmentInterviewDetailId()),
                        scheduleMap.get(candidate.getRecruitmentInterviewDetailId()),
                        feedbackCountMap.getOrDefault(candidate.getRecruitmentInterviewDetailId(), 0),
                        interviewerNameMap))
                .toList();
    }

    @Override
    public AgencyInternalAssessmentDetailView getAssessmentSubmittedCandidateDetail(
            Long agencyId,
            Long recruitmentNotificationId,
            Long recruitmentInterviewDetailId) {
        requirePositiveId(agencyId, "Agency is required.");
        requirePositiveId(recruitmentNotificationId, "Request selection is required.");
        requirePositiveId(recruitmentInterviewDetailId, "Candidate is required.");

        RecruitmentInterviewDetailEntity candidate = interviewDetailRepository
                .findInternalAssessmentSubmittedCandidateByAgencyAndNotificationAndId(
                        agencyId,
                        recruitmentNotificationId,
                        recruitmentInterviewDetailId)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Internal assessment candidate not found for this agency."));

        RecruitmentAssessmentFeedbackEntity assessment = assessmentFeedbackRepository
                .findByCandidateForInternalVacancy(
                        candidate.getRecruitmentNotification().getInternalVacancyOpening().getInternalVacancyOpeningId(),
                        recruitmentInterviewDetailId)
                .orElse(null);
        RecruitmentInternalLevelTwoScheduleEntity levelTwoSchedule = levelTwoScheduleRepository
                .findByRecruitmentInterviewDetailRecruitmentInterviewDetailId(recruitmentInterviewDetailId)
                .orElse(null);
        var feedback = levelTwoFeedbackRepository.findByCandidateId(recruitmentInterviewDetailId);

        InternalVacancyConsolidatedAssessmentView consolidatedAssessment = redactPanelIdentities(
                internalVacancyAssessmentService.getConsolidatedAssessment(recruitmentInterviewDetailId));

        return toDetailView(
                candidate,
                assessment,
                consolidatedAssessment,
                levelTwoSchedule,
                feedback);
    }

    @Override
    @Transactional
    public void scheduleLevelTwoInterview(
            Long agencyId,
            Long agencyUserId,
            Long recruitmentNotificationId,
            Long recruitmentInterviewDetailId,
            AgencyCandidateInterviewScheduleInput scheduleInput) {
        requirePositiveId(agencyId, "Agency is required.");
        requirePositiveId(agencyUserId, "Agency user is required.");
        requirePositiveId(recruitmentNotificationId, "Request selection is required.");
        requirePositiveId(recruitmentInterviewDetailId, "Candidate is required.");
        validateScheduleInput(scheduleInput);

        RecruitmentInterviewDetailEntity candidate = interviewDetailRepository
                .findInternalAssessmentSubmittedCandidateByAgencyAndNotificationAndIdForUpdate(
                        agencyId,
                        recruitmentNotificationId,
                        recruitmentInterviewDetailId)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Internal assessment candidate not found for this agency."));

        if (StringUtils.hasText(candidate.getFinalDecisionStatus())) {
            throw new RecruitmentNotificationException(
                    "Final decision is already taken for this candidate. Level 2 interview cannot be updated.");
        }

        RecruitmentAssessmentFeedbackEntity assessment = assessmentFeedbackRepository
                .findByRecruitmentInterviewDetailRecruitmentInterviewDetailId(recruitmentInterviewDetailId)
                .orElseThrow(() -> new RecruitmentNotificationException("Assessment details are not available."));

        if (!InternalVacancyLevelTwoEligibility.isQualified(assessment)) {
            throw new RecruitmentNotificationException(
                    "Only candidates scoring above 60% can be scheduled for Level 2 interview.");
        }

        RecruitmentInternalLevelTwoScheduleEntity schedule = levelTwoScheduleRepository
                .findByRecruitmentInterviewDetailRecruitmentInterviewDetailId(recruitmentInterviewDetailId)
                .orElseGet(RecruitmentInternalLevelTwoScheduleEntity::new);

        if (schedule.getRecruitmentInternalLevelTwoScheduleId() == null) {
            schedule.setRecruitmentInterviewDetail(candidate);
        }

        schedule.setScheduledByUserId(agencyUserId);
        schedule.setScheduledAt(LocalDateTime.now());
        schedule.setInterviewDateTime(scheduleInput.getInterviewDateTime());
        schedule.setInterviewTimeSlot(normalizeText(scheduleInput.getInterviewTimeSlot()));
        schedule.setMeetingLink(normalizeText(scheduleInput.getInterviewLink()));
        schedule.setRemarks(normalizeText(scheduleInput.getInterviewRemarks()));
        schedule.setHrTimeChangeRequested(false);
        schedule.setHrTimeChangeReason(null);
        schedule.setHrTimeChangeRequestedAt(null);
        schedule.setHrTimeChangeRequestedByUserId(null);
        schedule.setWorkflowStatus(resolveScheduledWorkflowStatus(schedule));
        InternalVacancyLevelTwoPanelMapper.activateConfiguredPanel(schedule, agencyUserId);
        levelTwoScheduleRepository.save(schedule);
    }

    private AgencyInternalAssessmentProjectView toProjectView(
            List<RecruitmentInterviewDetailEntity> groupedCandidates,
            Map<Long, RecruitmentAssessmentFeedbackEntity> assessmentMap) {
        RecruitmentInterviewDetailEntity firstCandidate = groupedCandidates.get(0);
        long recommendedCount = groupedCandidates.stream()
                .map(candidate -> assessmentMap.get(candidate.getRecruitmentInterviewDetailId()))
                .filter(Objects::nonNull)
                .filter(InternalVacancyLevelTwoEligibility::isQualified)
                .count();

        LocalDateTime latestAssessmentSubmittedAt = groupedCandidates.stream()
                .map(candidate -> resolveAssessmentSubmittedAt(
                        candidate,
                        assessmentMap.get(candidate.getRecruitmentInterviewDetailId())))
                .filter(Objects::nonNull)
                .max(LocalDateTime::compareTo)
                .orElse(null);

        return AgencyInternalAssessmentProjectView.builder()
                .recruitmentNotificationId(firstCandidate.getRecruitmentNotification().getRecruitmentNotificationId())
                .requestId(firstCandidate.getRecruitmentNotification().getRequestId())
                .projectName(firstCandidate.getRecruitmentNotification().getVacancyTargetName())
                .assessmentSubmittedCandidatesCount((long) groupedCandidates.size())
                .recommendedCandidatesCount(recommendedCount)
                .latestAssessmentSubmittedAt(latestAssessmentSubmittedAt)
                .build();
    }

    private AgencyInternalAssessmentCandidateView toCandidateView(
            RecruitmentInterviewDetailEntity candidate,
        RecruitmentAssessmentFeedbackEntity assessment,
        RecruitmentInternalLevelTwoScheduleEntity schedule,
        int levelTwoFeedbackSubmittedCount,
        Map<Long, String> interviewerNameMap) {
        boolean schedulingAllowed = isLevelTwoSchedulingAllowed(candidate, assessment);
        boolean levelTwoScheduled = isLevelTwoInterviewScheduled(schedule);
        boolean panelAssigned = schedule != null && schedule.getPanelAssignedAt() != null;
        boolean rescheduleRequested = schedule != null && Boolean.TRUE.equals(schedule.getHrTimeChangeRequested());

        return AgencyInternalAssessmentCandidateView.builder()
                .recruitmentNotificationId(candidate.getRecruitmentNotification().getRecruitmentNotificationId())
                .requestId(candidate.getRecruitmentNotification().getRequestId())
                .projectName(candidate.getRecruitmentNotification().getVacancyTargetName())
                .recruitmentInterviewDetailId(candidate.getRecruitmentInterviewDetailId())
                .candidateName(candidate.getCandidateName())
                .candidateEmail(candidate.getCandidateEmail())
                .candidateMobile(candidate.getCandidateMobile())
                .designationName(candidate.getDesignationVacancy() != null
                        && candidate.getDesignationVacancy().getDesignationMst() != null
                                ? candidate.getDesignationVacancy().getDesignationMst().getDesignationName()
                                : null)
                .levelCode(candidate.getDesignationVacancy() != null ? candidate.getDesignationVacancy().getLevelCode() : null)
                .totalExperience(candidate.getTotalExperience())
                .relevantExperience(candidate.getRelevantExperience())
                .joiningTime(candidate.getJoiningTime())
                .resumeFilePath(candidate.getResumeFilePath())
                .interviewerGrade(assessment != null ? assessment.getInterviewerGrade() : null)
                .recommendationStatus(toQualificationStatus(assessment))
                .interviewAuthority(resolveInterviewAuthorityLabel(assessment, interviewerNameMap))
                .assessmentSubmittedAt(resolveAssessmentSubmittedAt(candidate, assessment))
                .levelTwoInterviewDateTime(schedule != null ? schedule.getInterviewDateTime() : null)
                .levelTwoInterviewTimeSlot(schedule != null ? schedule.getInterviewTimeSlot() : null)
                .levelTwoMeetingLink(schedule != null ? schedule.getMeetingLink() : null)
                .levelTwoScheduledAt(schedule != null ? schedule.getScheduledAt() : null)
                .levelTwoScheduled(levelTwoScheduled)
                .levelTwoSchedulingAllowed(schedulingAllowed)
                .levelTwoPanelAssigned(panelAssigned)
                .levelTwoTimeChangeRequested(rescheduleRequested)
                .levelTwoTimeChangeReason(schedule != null ? schedule.getHrTimeChangeReason() : null)
                .levelTwoTimeChangeRequestedAt(schedule != null ? schedule.getHrTimeChangeRequestedAt() : null)
                .finalDecisionStatus(normalizeUpper(candidate.getFinalDecisionStatus()))
                .workflowStatus(InternalVacancyLevelTwoWorkflowStatusResolver.resolveForAgency(
                        schedule != null ? schedule.getWorkflowStatus() : null,
                        schedulingAllowed,
                        levelTwoScheduled,
                        panelAssigned,
                        rescheduleRequested,
                        levelTwoFeedbackSubmittedCount,
                        candidate.getFinalDecisionStatus()))
                .build();
    }

    private AgencyInternalAssessmentDetailView toDetailView(
            RecruitmentInterviewDetailEntity candidate,
            RecruitmentAssessmentFeedbackEntity assessment,
            InternalVacancyConsolidatedAssessmentView consolidatedAssessment,
            RecruitmentInternalLevelTwoScheduleEntity levelTwoSchedule,
            List<RecruitmentInternalLevelTwoFeedbackEntity> feedback) {
        int levelTwoFeedbackSubmittedCount = feedback.size();
        boolean decided = "SELECTED".equals(candidate.getFinalDecisionStatus())
                || "REJECTED".equals(candidate.getFinalDecisionStatus());
        boolean schedulingAllowed = isLevelTwoSchedulingAllowed(candidate, assessment);
        boolean levelTwoScheduled = isLevelTwoInterviewScheduled(levelTwoSchedule);
        boolean panelAssigned = levelTwoSchedule != null && levelTwoSchedule.getPanelAssignedAt() != null;
        boolean rescheduleRequested = levelTwoSchedule != null
                && Boolean.TRUE.equals(levelTwoSchedule.getHrTimeChangeRequested());
        return AgencyInternalAssessmentDetailView.builder()
                .levelTwoReports(decided ? feedback.stream().filter(f -> f.getSubmittedAt() != null)
                        .map(f -> new AgencyInternalAssessmentDetailView.PanelScore(f.getInterviewRatings(),
                                f.getTotalMarks(), f.getInterviewRatings() == null ? 20 : 35))
                        .toList() : List.of())
                .recruitmentNotificationId(candidate.getRecruitmentNotification().getRecruitmentNotificationId())
                .requestId(candidate.getRecruitmentNotification().getRequestId())
                .projectName(candidate.getRecruitmentNotification().getVacancyTargetName())
                .recruitmentInterviewDetailId(candidate.getRecruitmentInterviewDetailId())
                .candidateName(candidate.getCandidateName())
                .candidateEmail(candidate.getCandidateEmail())
                .candidateMobile(candidate.getCandidateMobile())
                .candidateEducation(candidate.getCandidateEducation())
                .designationName(candidate.getDesignationVacancy() != null
                        && candidate.getDesignationVacancy().getDesignationMst() != null
                                ? candidate.getDesignationVacancy().getDesignationMst().getDesignationName()
                                : null)
                .levelCode(candidate.getDesignationVacancy() != null ? candidate.getDesignationVacancy().getLevelCode() : null)
                .totalExperience(candidate.getTotalExperience())
                .relevantExperience(candidate.getRelevantExperience())
                .joiningTime(candidate.getJoiningTime())
                .resumeFilePath(candidate.getResumeFilePath())
                .initialInterviewDateTime(candidate.getInterviewDateTime())
                .initialInterviewTimeSlot(candidate.getInterviewTimeSlot())
                .initialInterviewLink(candidate.getInterviewLink())
                .assessment(toAgencyAssessmentView(assessment))
                .consolidatedAssessment(consolidatedAssessment)
                .levelTwoInterviewDateTime(levelTwoSchedule != null ? levelTwoSchedule.getInterviewDateTime() : null)
                .levelTwoInterviewTimeSlot(levelTwoSchedule != null ? levelTwoSchedule.getInterviewTimeSlot() : null)
                .levelTwoMeetingLink(levelTwoSchedule != null ? levelTwoSchedule.getMeetingLink() : null)
                .levelTwoRemarks(levelTwoSchedule != null ? levelTwoSchedule.getRemarks() : null)
                .levelTwoScheduledAt(levelTwoSchedule != null ? levelTwoSchedule.getScheduledAt() : null)
                .levelTwoScheduled(levelTwoScheduled)
                .levelTwoSchedulingAllowed(schedulingAllowed)
                .levelTwoPanelAssigned(panelAssigned)
                .levelTwoTimeChangeRequested(rescheduleRequested)
                .levelTwoTimeChangeReason(levelTwoSchedule != null ? levelTwoSchedule.getHrTimeChangeReason() : null)
                .levelTwoTimeChangeRequestedAt(
                        levelTwoSchedule != null ? levelTwoSchedule.getHrTimeChangeRequestedAt() : null)
                .finalDecisionStatus(normalizeUpper(candidate.getFinalDecisionStatus()))
                .workflowStatus(InternalVacancyLevelTwoWorkflowStatusResolver.resolveForAgency(
                        levelTwoSchedule != null ? levelTwoSchedule.getWorkflowStatus() : null,
                        schedulingAllowed,
                        levelTwoScheduled,
                        panelAssigned,
                        rescheduleRequested,
                        levelTwoFeedbackSubmittedCount,
                        candidate.getFinalDecisionStatus()))
                .build();
    }

    private Map<Long, RecruitmentAssessmentFeedbackEntity> loadAssessmentMap(
            List<RecruitmentInterviewDetailEntity> candidates) {
        List<Long> candidateIds = candidates.stream()
                .map(RecruitmentInterviewDetailEntity::getRecruitmentInterviewDetailId)
                .toList();
        return assessmentFeedbackRepository.findByRecruitmentInterviewDetailIds(candidateIds)
                .stream()
                .collect(Collectors.toMap(
                        feedback -> feedback.getRecruitmentInterviewDetail().getRecruitmentInterviewDetailId(),
                        Function.identity(),
                        (left, right) -> left,
                        LinkedHashMap::new));
    }

    private Map<Long, RecruitmentInternalLevelTwoScheduleEntity> loadLevelTwoScheduleMap(
            List<RecruitmentInterviewDetailEntity> candidates) {
        List<Long> candidateIds = candidates.stream()
                .map(RecruitmentInterviewDetailEntity::getRecruitmentInterviewDetailId)
                .toList();
        return levelTwoScheduleRepository.findByRecruitmentInterviewDetailRecruitmentInterviewDetailIdIn(candidateIds)
                .stream()
                .collect(Collectors.toMap(
                        schedule -> schedule.getRecruitmentInterviewDetail().getRecruitmentInterviewDetailId(),
                        Function.identity(),
                        (left, right) -> left,
                        LinkedHashMap::new));
    }

    private Map<Long, Integer> loadLevelTwoFeedbackCountMap(List<RecruitmentInterviewDetailEntity> candidates) {
        List<Long> candidateIds = candidates.stream()
                .map(RecruitmentInterviewDetailEntity::getRecruitmentInterviewDetailId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (candidateIds.isEmpty()) {
            return Map.of();
        }
        return levelTwoFeedbackRepository.findByCandidateIds(candidateIds).stream()
                .collect(Collectors.toMap(
                        feedback -> feedback.getSchedule()
                                .getRecruitmentInterviewDetail()
                                .getRecruitmentInterviewDetailId(),
                        feedback -> 1,
                        Integer::sum,
                        LinkedHashMap::new));
    }

    private boolean isLevelTwoInterviewScheduled(RecruitmentInternalLevelTwoScheduleEntity schedule) {
        return schedule != null && schedule.getInterviewDateTime() != null;
    }

    private InternalVacancyLevelTwoWorkflowStatus resolveScheduledWorkflowStatus(
            RecruitmentInternalLevelTwoScheduleEntity schedule) {
        if (schedule == null) {
            return null;
        }
        return schedule.getPanelAssignedAt() != null
                ? InternalVacancyLevelTwoWorkflowStatus.L2_PANEL_ASSIGNED
                : InternalVacancyLevelTwoWorkflowStatus.L2_SCHEDULED;
    }

    private Map<Long, String> loadInterviewerNameMap(Collection<RecruitmentAssessmentFeedbackEntity> assessments) {
        List<Long> interviewerUserIds = assessments.stream()
                .map(RecruitmentAssessmentFeedbackEntity::getInterviewerUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (interviewerUserIds.isEmpty()) {
            return Map.of();
        }

        return userRepository.findAllById(interviewerUserIds)
                .stream()
                .collect(Collectors.toMap(
                        User::getId,
                        this::resolveUserLabel,
                        (left, right) -> left,
                        LinkedHashMap::new));
    }

    private DepartmentInterviewAssessmentView toAgencyAssessmentView(RecruitmentAssessmentFeedbackEntity assessment) {
        if (assessment == null) {
            return null;
        }

        return DepartmentInterviewAssessmentView.builder()
                .recruitmentAssessmentFeedbackId(assessment.getRecruitmentAssessmentFeedbackId())
                .candidateName(assessment.getCandidateName())
                .interviewDateTime(assessment.getInterviewDateTime())
                .mobile(assessment.getMobile())
                .designationName(assessment.getDesignationName())
                .levelCode(assessment.getLevelCode())
                .email(assessment.getEmail())
                .alternateEmail(assessment.getAltEmail())
                .qualification(assessment.getQualification())
                .totalExperience(assessment.getTotalExperience())
                .communicationSkillMarks(assessment.getCommunicationSkillMarks())
                .interviewRatings(assessment.getInterviewRatings())
                .technicalSkillMarks(assessment.getTechnicalSkillMarks())
                .leadershipQualityMarks(assessment.getLeadershipQualityMarks())
                .relevantExperienceMarks(assessment.getRelevantExperienceMarks())
                .interviewerGrade(normalizeUpper(assessment.getInterviewerGrade()))
                .recommendationStatus(toQualificationStatus(assessment))
                .assessmentRemarks(assessment.getAssessmentRemarks())
                .finalRemarks(assessment.getFinalRemarks())
                .submittedAt(assessment.getCreatedDateTime())
                .panelMembers(List.of())
                .build();
    }

    static InternalVacancyConsolidatedAssessmentView redactPanelIdentities(
            InternalVacancyConsolidatedAssessmentView assessment) {
        if (assessment == null) {
            return null;
        }

        List<InternalVacancyAssessmentView> sourceAssessments = assessment.getIndividualAssessments();
        List<InternalVacancyAssessmentView> redactedAssessments = sourceAssessments == null
                ? List.of()
                : sourceAssessments.stream()
                        .filter(Objects::nonNull)
                        .map(RecruitmentAgencyInternalAssessmentServiceImpl::redactPanelIdentity)
                        .toList();

        return InternalVacancyConsolidatedAssessmentView.builder()
                .recruitmentInterviewDetailId(assessment.getRecruitmentInterviewDetailId())
                .candidateName(assessment.getCandidateName())
                .requestId(assessment.getRequestId())
                .totalPanels(assessment.getTotalPanels())
                .submittedAssessments(assessment.getSubmittedAssessments())
                .averageScore(assessment.getAverageScore())
                .individualAssessments(redactedAssessments)
                .isSelectionCriteriaMet(assessment.isSelectionCriteriaMet())
                .build();
    }

    private static InternalVacancyAssessmentView redactPanelIdentity(InternalVacancyAssessmentView assessment) {
        return InternalVacancyAssessmentView.builder()
                .assessmentId(assessment.getAssessmentId())
                .interviewRatings(assessment.getInterviewRatings())
                .technicalScore(assessment.getTechnicalScore())
                .communicationScore(assessment.getCommunicationScore())
                .leadershipScore(assessment.getLeadershipScore())
                .relevantExperienceScore(assessment.getRelevantExperienceScore())
                .totalScore(assessment.getTotalScore())
                .remarks(assessment.getRemarks())
                .interviewerGrade(assessment.getInterviewerGrade())
                .recommendationStatus(assessment.getRecommendationStatus())
                .submittedAt(assessment.getSubmittedAt())
                .build();
    }

    private LocalDateTime resolveAssessmentSubmittedAt(
            RecruitmentInterviewDetailEntity candidate,
            RecruitmentAssessmentFeedbackEntity assessment) {
        if (candidate.getAssessmentSubmittedAt() != null) {
            return candidate.getAssessmentSubmittedAt();
        }
        return assessment != null ? assessment.getCreatedDateTime() : null;
    }

    private boolean isLevelTwoSchedulingAllowed(
            RecruitmentInterviewDetailEntity candidate,
            RecruitmentAssessmentFeedbackEntity assessment) {
        return assessment != null
                && InternalVacancyLevelTwoEligibility.isQualified(assessment)
                && !StringUtils.hasText(candidate.getFinalDecisionStatus());
    }

    private String toQualificationStatus(RecruitmentAssessmentFeedbackEntity assessment) {
        if (assessment == null) {
            return null;
        }
        return InternalVacancyLevelTwoEligibility.isQualified(assessment) ? "QUALIFIED" : "NOT_QUALIFIED";
    }

    private String resolveInterviewAuthorityLabel(
            RecruitmentAssessmentFeedbackEntity assessment,
            Map<Long, String> interviewerNameMap) {
        if (assessment == null) {
            return null;
        }
        if (assessment.getInterviewerUserId() != null) {
            String interviewerName = interviewerNameMap.get(assessment.getInterviewerUserId());
            if (StringUtils.hasText(interviewerName)) {
                return interviewerName;
            }
        }
        return normalizeText(assessment.getInterviewAuthority());
    }

    private String resolveUserLabel(User user) {
        if (user == null) {
            return null;
        }
        if (StringUtils.hasText(user.getName())) {
            return user.getName().trim();
        }
        return normalizeText(user.getEmail());
    }

    private void validateScheduleInput(AgencyCandidateInterviewScheduleInput scheduleInput) {
        if (scheduleInput == null) {
            throw new RecruitmentNotificationException("Level 2 interview details are required.");
        }
        if (scheduleInput.getInterviewDateTime() == null) {
            throw new RecruitmentNotificationException("Level 2 interview date is required.");
        }
        if (!StringUtils.hasText(scheduleInput.getInterviewTimeSlot())) {
            throw new RecruitmentNotificationException("Level 2 interview time slot is required.");
        }
        if (!StringUtils.hasText(scheduleInput.getInterviewLink())) {
            throw new RecruitmentNotificationException("Level 2 meeting link is required.");
        }
    }

    private void requirePositiveId(Long value, String message) {
        if (value == null || value < 1) {
            throw new RecruitmentNotificationException(message);
        }
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeUpper(String value) {
        return StringUtils.hasText(value) ? value.trim().toUpperCase() : null;
    }
}
