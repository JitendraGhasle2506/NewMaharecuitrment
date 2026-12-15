package com.maharecruitment.gov.in.recruitment.repository.projection;

public interface AgencyVacancySummary {
    Long getNotificationId();
    String getDesignationName();
    String getLevelName();
    Long getNumberOfVacancy();
    Long getSubmittedApplicantCount();
    Long getRejectedCount();
    Long getInProcessCount();
}
