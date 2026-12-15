package com.maharecruitment.gov.in.recruitment.service.model;

import java.util.List;

import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class InternalVacancyCandidateListView {

    private Long internalVacancyOpeningId;
    private Long recruitmentNotificationId;
    private String requestId;
    private String projectName;
    private RecruitmentNotificationStatus notificationStatus;
    private boolean canShortlistCandidates;
    private boolean canSubmitInterviewFeedback;
    private InternalVacancyCandidateFilterType activeFilter;
    private Long totalCandidates;
    private Long pendingReviewCandidates;
    private Long shortlistedCandidates;
    private Long rejectedCandidates;
    private Long interviewScheduledCandidates;
    private Long feedbackSubmittedCandidates;
    private long levelTwoScheduledCount;
    private long levelTwoConductedCount;
    private List<InternalVacancySubmittedCandidateView> candidates;

    public String getNotificationStatusLabel() {
        return notificationStatus == null ? "-" : notificationStatus.name().replace('_', ' ');
    }
}
