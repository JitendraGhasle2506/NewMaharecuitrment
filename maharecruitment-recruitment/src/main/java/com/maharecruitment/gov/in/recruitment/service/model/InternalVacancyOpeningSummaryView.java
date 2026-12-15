package com.maharecruitment.gov.in.recruitment.service.model;

import java.time.LocalDateTime;
import java.util.List;

import com.maharecruitment.gov.in.recruitment.dto.hr.InternalVacancyRequirementForm;
import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class InternalVacancyOpeningSummaryView {

    private Long internalVacancyOpeningId;
    private String requestId;
    private Long projectId;
    private String projectName;
    private int designationCount;
    private List<InternalVacancyRequirementForm> requirements;
    private long totalVacancies;
    private long totalApplications;
    private long newApplications;
    private InternalVacancyOpeningStatus status;
    private LocalDateTime createdDateTime;
    private String createdByEmail;
    private String createdByName;
    private boolean jobDescriptionAvailable;
}
