package com.maharecruitment.gov.in.recruitment.dto.internal;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import com.maharecruitment.gov.in.recruitment.entity.InternalInterviewRatings;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InternalInterviewAssessmentForm {

    @Size(max = 255, message = "Interview authority must not exceed 255 characters.")
    private String interviewAuthority;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime interviewDateTime;

    @Size(max = 15, message = "Mobile number must not exceed 15 digits.")
    private String mobile;

    @Size(max = 255, message = "Email must not exceed 255 characters.")
    private String email;

    @Size(max = 255, message = "Alternate email must not exceed 255 characters.")
    private String alternateEmail;

    @Size(max = 255, message = "Qualification must not exceed 255 characters.")
    private String qualification;

    private BigDecimal totalExperience;

    private InternalInterviewRatings interviewRatings = new InternalInterviewRatings();

    @AssertTrue(message = "Choose a rating from 1 to 5 or NE for each of the seven criteria.")
    public boolean isRatingsComplete() {
        return interviewRatings != null && interviewRatings.isComplete();
    }

    @Size(max = 1000, message = "Assessment remarks must not exceed 1000 characters.")
    private String assessmentRemarks;

    @Size(max = 1000, message = "Final remarks must not exceed 1000 characters.")
    private String finalRemarks;

    @Valid
    @Size(max = 5, message = "Maximum 5 panel members are allowed.")
    private List<InternalInterviewAssessmentPanelMemberForm> panelMembers = new ArrayList<>();
}
