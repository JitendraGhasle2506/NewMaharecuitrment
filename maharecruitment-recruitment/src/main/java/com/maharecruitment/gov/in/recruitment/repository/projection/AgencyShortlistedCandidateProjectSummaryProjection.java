package com.maharecruitment.gov.in.recruitment.repository.projection;

import java.time.LocalDateTime;

public interface AgencyShortlistedCandidateProjectSummaryProjection {

    Long getRecruitmentNotificationId();

    Long getProjectId();

    Long getCellId();

    String getRequestId();

    String getProjectName();

    Long getShortlistedCandidatesCount();

    Long getVacancyId();
    String getDesignationName();
    String getLevelName();
    Long getVacancies();
    Long getSubmittedCount();
    Long getRejectedCount();
    Long getInProcessCount();
    Long getScheduledCount();

    Long getSelectedCount();
    LocalDateTime getNotifiedAt();
    String getNotificationStatus();

    LocalDateTime getLatestShortlistedAt();
}
