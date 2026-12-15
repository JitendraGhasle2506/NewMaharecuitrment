package com.maharecruitment.gov.in.recruitment.dto.internal;

import com.maharecruitment.gov.in.recruitment.entity.InternalInterviewRatings;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InternalVacancyLevelTwoFeedbackForm {

    private InternalInterviewRatings interviewRatings = new InternalInterviewRatings();

    @AssertTrue(message = "Select 1 to 5 or NE for each of the seven skills.")
    public boolean isRatingsComplete() {
        return interviewRatings != null && interviewRatings.isComplete();
    }

    @Size(max = 1000, message = "Assessment remarks must not exceed 1000 characters.")
    private String assessmentRemarks;

    @Size(max = 1000, message = "Final remarks must not exceed 1000 characters.")
    private String finalRemarks;
}
