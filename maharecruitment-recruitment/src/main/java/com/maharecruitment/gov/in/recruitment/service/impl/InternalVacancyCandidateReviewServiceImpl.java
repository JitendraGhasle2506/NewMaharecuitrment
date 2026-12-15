package com.maharecruitment.gov.in.recruitment.service.impl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyPanelAssessmentEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInterviewDetailEntity;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationEntity;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInterviewDetailRepository;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentNotificationRepository;
import com.maharecruitment.gov.in.recruitment.repository.projection.InternalVacancyCandidateRequestSummaryMetricsProjection;
import com.maharecruitment.gov.in.recruitment.repository.projection.InternalVacancyCandidateRequestSummaryProjection;
import com.maharecruitment.gov.in.recruitment.repository.InternalVacancyPanelAssessmentRepository;
import com.maharecruitment.gov.in.recruitment.service.InternalVacancyCandidateReviewService;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyCandidateListView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyCandidateRequestListMetricsView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyCandidateRequestSummaryView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancySubmittedCandidateView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoEligibility;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoProgress;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoWorkflowStatus;

@Service
@Transactional(readOnly = true)
public class InternalVacancyCandidateReviewServiceImpl implements InternalVacancyCandidateReviewService {

    private static final Logger log = LoggerFactory.getLogger(InternalVacancyCandidateReviewServiceImpl.class);

    private final RecruitmentNotificationRepository notificationRepository;
    private final RecruitmentInterviewDetailRepository interviewDetailRepository;
    private final InternalVacancyPanelAssessmentRepository assessmentRepository;
    
    public InternalVacancyCandidateReviewServiceImpl(
            RecruitmentNotificationRepository notificationRepository,
            RecruitmentInterviewDetailRepository interviewDetailRepository,
            InternalVacancyPanelAssessmentRepository assessmentRepository) {
        this.notificationRepository = notificationRepository;
        this.interviewDetailRepository = interviewDetailRepository;
        this.assessmentRepository = assessmentRepository;
    }

    @Override
    public Page<InternalVacancyCandidateRequestSummaryView> getCandidateRequestSummaryPage(
            String searchText,
            Pageable pageable) {
        return interviewDetailRepository.findInternalVacancyCandidateRequestSummaryPage(
                        buildSearchPattern(searchText),
                        pageable)
                .map(this::toSummaryView);
    }

    @Override
    public InternalVacancyCandidateRequestListMetricsView getCandidateRequestSummaryMetrics(String searchText) {
        InternalVacancyCandidateRequestSummaryMetricsProjection metrics = interviewDetailRepository
                .summarizeInternalVacancyCandidateRequestMetrics(buildSearchPattern(searchText));

        return InternalVacancyCandidateRequestListMetricsView.builder()
                .requestCount(toSafeLong(metrics != null ? metrics.getRequestCount() : null))
                .totalCandidates(toSafeLong(metrics != null ? metrics.getTotalCandidates() : null))
                .pendingReviewCandidates(toSafeLong(metrics != null ? metrics.getPendingReviewCandidates() : null))
                .shortlistedCandidates(toSafeLong(metrics != null ? metrics.getShortlistedCandidates() : null))
                .rejectedCandidates(toSafeLong(metrics != null ? metrics.getRejectedCandidates() : null))
                .interviewScheduledCandidates(
                        toSafeLong(metrics != null ? metrics.getInterviewScheduledCandidates() : null))
                .feedbackSubmittedCandidates(
                        toSafeLong(metrics != null ? metrics.getFeedbackSubmittedCandidates() : null))
                .build();
    }

    @Override
    public InternalVacancyCandidateListView getSubmittedCandidatesByRequestId(String requestId) {
        String normalizedRequestId = normalizeRequestId(requestId);

        RecruitmentNotificationEntity notification = notificationRepository.findByRequestIdIgnoreCase(normalizedRequestId)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Recruitment notification not found for request id: " + normalizedRequestId));
        if (notification.getInternalVacancyOpening() == null) {
            throw new RecruitmentNotificationException(
                    "This request id does not belong to an internal vacancy recruitment flow.");
        }

        return buildCandidateList(notification, normalizedRequestId, true);
    }

    @Override
    public InternalVacancyCandidateListView getSubmittedCandidatesByRequestIdForOwner(
            String requestId,
            String actorEmail) {
        String normalizedRequestId = normalizeRequestId(requestId);
        String normalizedActorEmail = normalizeActorEmail(actorEmail);

        RecruitmentNotificationEntity notification = notificationRepository
                .findInternalVacancyForOwnerByRequestId(normalizedRequestId, normalizedActorEmail)
                .orElseThrow(() -> new RecruitmentNotificationException(
                        "Internal vacancy request not found or you are not allowed to view its applications."));

        return buildCandidateList(notification, normalizedRequestId, false);
    }

    private InternalVacancyCandidateListView buildCandidateList(
            RecruitmentNotificationEntity notification,
            String normalizedRequestId,
            boolean includeAssessmentSummary) {

        var active = interviewDetailRepository.findActiveCandidatesForInternalVacancyByRequestId(normalizedRequestId);
        Set<String> assigned = includeAssessmentSummary
                ? PanelFeedback.assignedAuthorities(notification.getInternalVacancyOpening()) : Set.of();
        List<Long> ids = includeAssessmentSummary
                ? active.stream().map(RecruitmentInterviewDetailEntity::getRecruitmentInterviewDetailId).toList()
                : List.of();
        Map<Long, Map<String, InternalVacancyPanelAssessmentEntity>> feedback = ids.isEmpty() ? Map.of()
                : PanelFeedback.byCandidate(assessmentRepository.findSubmittedForCandidates(ids));
        Map<Long, InternalVacancyLevelTwoProgress> roundTwo = ids.isEmpty() ? Map.of()
                : assessmentRepository.findLevelTwoProgress(ids).stream()
                        .collect(Collectors.toMap(InternalVacancyLevelTwoProgress::candidateId, progress -> progress));
        LocalDateTime now = LocalDateTime.now();
        List<InternalVacancySubmittedCandidateView> candidates = active.stream()
                .map(candidate -> toCandidateView(candidate, assigned,
                        includeAssessmentSummary ? feedback.getOrDefault(candidate.getRecruitmentInterviewDetailId(), Map.of())
                                : Map.of(), includeAssessmentSummary ? roundTwo.get(candidate.getRecruitmentInterviewDetailId()) : null,
                        now))
                .toList();

        log.info(
                "Loaded internal vacancy submitted candidates. requestId={}, recruitmentNotificationId={}, candidateCount={}",
                notification.getRequestId(),
                notification.getRecruitmentNotificationId(),
                candidates.size());

        return InternalVacancyCandidateListView.builder()
                .internalVacancyOpeningId(notification.getInternalVacancyOpening().getInternalVacancyOpeningId())
                .recruitmentNotificationId(notification.getRecruitmentNotificationId())
                .requestId(notification.getRequestId())
                .projectName(java.util.Objects.toString(notification.getVacancyTargetName(), "-"))
                .notificationStatus(notification.getStatus())
                .feedbackSubmittedCandidates(candidates.stream().filter(InternalVacancySubmittedCandidateView::isInterviewConducted).count())
                .interviewScheduledCandidates(candidates.stream().filter(c -> !c.isInterviewConducted()
                        && c.getCandidateStatus() == RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY).count())
                .levelTwoScheduledCount(candidates.stream().filter(c -> c.getLevelTwo() != null && c.getLevelTwo().isScheduled()).count())
                .levelTwoConductedCount(candidates.stream().filter(c -> c.getLevelTwo() != null && c.getLevelTwo().submitted() > 0).count())
                .candidates(candidates)
                .build();
    }


    private InternalVacancySubmittedCandidateView toCandidateView(
            RecruitmentInterviewDetailEntity candidate,
            Set<String> assigned, Map<String, InternalVacancyPanelAssessmentEntity> feedback,
            InternalVacancyLevelTwoProgress roundTwo, LocalDateTime now) {
        String designationName = candidate.getDesignationVacancy() != null
                && candidate.getDesignationVacancy().getDesignationMst() != null
                        ? candidate.getDesignationVacancy().getDesignationMst().getDesignationName()
                        : "-";

        PanelFeedback summary = PanelFeedback.summarize(assigned, feedback);
        boolean qualified = feedback.size() >= 2 && feedback.values().stream()
                .allMatch(a -> InternalVacancyLevelTwoEligibility.isQualified(a.getTotalScore()));
        // Older requests could have a ready record after only one review.
        if (roundTwo != null && roundTwo.status() == InternalVacancyLevelTwoWorkflowStatus.READY_FOR_L2
                && roundTwo.interviewDateTime() == null && roundTwo.submitted() == 0 && !qualified) {
            roundTwo = null;
        }

        return InternalVacancySubmittedCandidateView.builder()
                .recruitmentNotificationId(candidate.getRecruitmentNotification() != null
                        ? candidate.getRecruitmentNotification().getRecruitmentNotificationId()
                        : null)
                .requestId(candidate.getRecruitmentNotification() != null
                        ? candidate.getRecruitmentNotification().getRequestId()
                        : null)
                .projectName(candidate.getRecruitmentNotification() != null ? java.util.Objects.toString(candidate.getRecruitmentNotification().getVacancyTargetName(), "-") : "-")
                .recruitmentInterviewDetailId(candidate.getRecruitmentInterviewDetailId())
                .agencyId(candidate.getAgency() != null ? candidate.getAgency().getAgencyId() : null)
                .agencyName(candidate.getAgency() != null ? candidate.getAgency().getAgencyName() : "-")
                .designationVacancyId(candidate.getDesignationVacancy() != null
                        ? candidate.getDesignationVacancy().getRecruitmentDesignationVacancyId()
                        : null)
                .designationName(designationName)
                .levelCode(candidate.getDesignationVacancy() != null ? candidate.getDesignationVacancy().getLevelCode() : null)
                .candidateName(candidate.getCandidateName())
                .candidateEmail(candidate.getCandidateEmail())
                .candidateMobile(candidate.getCandidateMobile())
                .candidateEducation(candidate.getCandidateEducation())
                .totalExperience(candidate.getTotalExperience())
                .relevantExperience(candidate.getRelevantExperience())
                .joiningTime(candidate.getJoiningTime())
                .tentativeJoiningDate(candidate.getTentativeJoiningDate())
                .resumeOriginalName(candidate.getResumeOriginalName())
                .resumeFilePath(candidate.getResumeFilePath())
                .candidateStatus(candidate.getCandidateStatus())
                .departmentShortlistRemarks(candidate.getDepartmentShortlistRemarks())
                .submittedAt(candidate.getCreatedDateTime())
                .interviewDateTime(candidate.getInterviewDateTime())
                .interviewTimeSlot(candidate.getInterviewTimeSlot())
                .interviewLink(candidate.getInterviewLink())
                .interviewChangeRequested(candidate.getDepartmentInterviewChangeRequested())
                .interviewChangeRequestedAt(candidate.getDepartmentInterviewChangeRequestedAt())
                .assessmentSubmitted(candidate.getAssessmentSubmitted())
                .levelTwoQualified(qualified)
                .levelTwo(roundTwo)
                .levelTwoTimePassed(roundTwo != null && roundTwo.isScheduled() && roundTwo.interviewDateTime().isBefore(now))
                .averagePanelScore(summary.average())
                .submittedAssessmentCount((long) feedback.size())
                .assignedAuthorityCount(assigned.size())
                .remainingFeedbackCount(summary.remaining())
                .interviewConducted(!feedback.isEmpty() || Boolean.TRUE.equals(candidate.getAssessmentSubmitted()))
                .scheduledTimePassed(candidate.getInterviewDateTime() != null && candidate.getInterviewDateTime().isBefore(now))
                .finalDecisionStatus(candidate.getFinalDecisionStatus())
                .finalDecisionRemarks(candidate.getFinalDecisionRemarks())
                .finalDecisionAt(candidate.getFinalDecisionAt())
                .build();
    }

    private String normalizeRequestId(String requestId) {
        if (!StringUtils.hasText(requestId)) {
            throw new RecruitmentNotificationException("Request id is required.");
        }
        return requestId.trim().toUpperCase();
    }

    private String normalizeActorEmail(String actorEmail) {
        if (!StringUtils.hasText(actorEmail)) {
            throw new RecruitmentNotificationException("Authenticated user is required.");
        }
        return actorEmail.trim();
    }

    private InternalVacancyCandidateRequestSummaryView toSummaryView(
            InternalVacancyCandidateRequestSummaryProjection projection) {
        return InternalVacancyCandidateRequestSummaryView.builder()
                .requestId(projection.getRequestId())
                .projectName(projection.getProjectName())
                .totalCandidates(toSafeLong(projection.getTotalCandidates()))
                .pendingReviewCandidates(toSafeLong(projection.getPendingReviewCandidates()))
                .shortlistedCandidates(toSafeLong(projection.getShortlistedCandidates()))
                .rejectedCandidates(toSafeLong(projection.getRejectedCandidates()))
                .interviewScheduledCandidates(toSafeLong(projection.getInterviewScheduledCandidates()))
                .feedbackSubmittedCandidates(toSafeLong(projection.getFeedbackSubmittedCandidates()))
                .latestSubmittedAt(projection.getLatestSubmittedAt())
                .build();
    }

    private long toSafeLong(Long value) {
        return value == null ? 0L : value;
    }

    private String buildSearchPattern(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return "%" + value.trim().toUpperCase(Locale.ROOT) + "%";
    }
}
