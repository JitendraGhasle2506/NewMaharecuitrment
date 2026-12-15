package com.maharecruitment.gov.in.recruitment.service.model;

import java.time.LocalDateTime;
import java.util.List;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyShortlistedCandidateProjectSummaryProjection;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AgencyShortlistedCandidateProjectView {

    private Long recruitmentNotificationId;
    private List<Long> notificationIds;
    private List<AgencyShortlistedCandidateProjectSummaryProjection> vacancies;
    private String requestId;
    private String projectName;
    private Long shortlistedCandidatesCount;
    private LocalDateTime latestShortlistedAt;
}
