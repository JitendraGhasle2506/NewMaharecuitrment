package com.maharecruitment.gov.in.recruitment.service.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AgencyShortlistedCandidateView {

    private Long recruitmentNotificationId;
    private String requestId;
    private String projectName;
    private Long recruitmentInterviewDetailId;
    private String candidateName;
    private String candidateEmail;
    private String candidateMobile;
    private String designationName;
    private String levelCode;
    private BigDecimal totalExperience;
    private BigDecimal relevantExperience;
    private String joiningTime;
    private String resumeFilePath;
    private RecruitmentCandidateStatus candidateStatus;
    private LocalDateTime departmentShortlistedAt;
    private String departmentShortlistRemarks;
    private LocalDateTime interviewDateTime;
    private String interviewTimeSlot;
    private String interviewLink;
    private String interviewRemarks;
    private Boolean assessmentSubmitted;
    private boolean levelOneReportAvailable;
    private boolean levelTwoReportAvailable;
    private String finalDecisionStatus;

    public boolean isSelected() {
        return "SELECTED".equals(finalDecisionStatus);
    }

    public boolean isRejected() {
        return "REJECTED".equals(finalDecisionStatus)
                || (finalDecisionStatus == null && candidateStatus == RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT);
    }

    public boolean isInterviewSchedulingAllowed() {
        return finalDecisionStatus == null && !Boolean.TRUE.equals(assessmentSubmitted)
                && (candidateStatus == RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT
                    || candidateStatus == RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY);
    }

    public String getStageLabel() {
        if (isSelected()) return "Selected";
        if (isRejected()) return "Rejected";
        if (Boolean.TRUE.equals(assessmentSubmitted)) return "L1 feedback submitted";
        if (candidateStatus == null) return "Submitted";
        return switch (candidateStatus) {
            case SHORTLISTED_BY_DEPARTMENT -> "Shortlisted";
            case INTERVIEW_REQUEST_SENT_BY_AGENCY -> "Interview requested";
            case INTERVIEW_SCHEDULED_BY_AGENCY -> "L1 interview scheduled";
            default -> "Submitted";
        };
    }
}
