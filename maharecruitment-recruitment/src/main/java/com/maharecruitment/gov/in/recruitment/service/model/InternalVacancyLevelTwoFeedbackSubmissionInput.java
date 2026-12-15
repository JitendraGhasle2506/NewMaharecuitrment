package com.maharecruitment.gov.in.recruitment.service.model;

import com.maharecruitment.gov.in.recruitment.entity.InternalInterviewRatings;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class InternalVacancyLevelTwoFeedbackSubmissionInput {

    private InternalInterviewRatings interviewRatings;
    private String interviewerGrade;
    private String recommendationStatus;
    private String assessmentRemarks;
    private String finalRemarks;
}
