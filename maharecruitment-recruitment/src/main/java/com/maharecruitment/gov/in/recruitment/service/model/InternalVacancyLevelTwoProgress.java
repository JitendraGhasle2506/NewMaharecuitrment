package com.maharecruitment.gov.in.recruitment.service.model;

import java.time.LocalDateTime;

public record InternalVacancyLevelTwoProgress(
        Long candidateId,
        InternalVacancyLevelTwoWorkflowStatus status,
        LocalDateTime interviewDateTime,
        String interviewTimeSlot,
        long assigned,
        long submitted,
        long remaining) {

    public boolean isScheduled() {
        return interviewDateTime != null && submitted == 0
                && status != InternalVacancyLevelTwoWorkflowStatus.L2_RESCHEDULE_REQUESTED;
    }

    public String getLabel() {
        if (submitted > 0) return "L2 · Conducted";
        if (status == InternalVacancyLevelTwoWorkflowStatus.L2_RESCHEDULE_REQUESTED) {
            return "L2 · Reschedule requested";
        }
        return interviewDateTime == null ? "L2 · Qualified" : "L2 · Scheduled";
    }
}
