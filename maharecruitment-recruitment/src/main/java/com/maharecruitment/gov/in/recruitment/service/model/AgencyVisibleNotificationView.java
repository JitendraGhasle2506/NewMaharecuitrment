package com.maharecruitment.gov.in.recruitment.service.model;

import java.time.LocalDateTime;
import java.util.List;

import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyVacancySummary;

import com.maharecruitment.gov.in.recruitment.entity.AgencyNotificationTrackingStatus;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AgencyVisibleNotificationView {

    private Long recruitmentNotificationId;

    private String requestId;

    private Long departmentRegistrationId;

    private Long departmentProjectApplicationId;

    private Long projectId;

    private String projectName;

    private Long submittedApplicantCount;

    @Builder.Default
    private List<AgencyVacancySummary> vacancies = List.of();

    private Integer releasedRank;

    private LocalDateTime notifiedAt;

    private AgencyNotificationTrackingStatus trackingStatus;

    private RecruitmentNotificationStatus notificationStatus;
}

