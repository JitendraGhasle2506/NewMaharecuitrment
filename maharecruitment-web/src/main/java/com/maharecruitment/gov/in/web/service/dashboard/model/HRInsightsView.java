package com.maharecruitment.gov.in.web.service.dashboard.model;

import java.util.List;

/** Extra HR dashboard content: action queue, recruitment pipeline, payroll summary and people events. */
public record HRInsightsView(
        List<ActionItem> actions,
        List<StageCount> requestStages,
        List<StageCount> vacancyStages,
        List<StageCount> candidateStages,
        int hiringRequestsPending,
        int hiringRequestsInProgress,
        int hiringRequestsClosed,
        int relievingInProgress,
        int exitsThisMonth,
        int activePips,
        PayrollSummary payroll,
        List<PersonEvent> birthdays,
        List<PersonEvent> anniversaries) {

    /** One thing HR has to act on. tone is red, amber, blue or green. */
    public record ActionItem(String label, int count, String url, String tone, String icon) {
    }

    /** A pipeline stage with its count and its bar width (0-100) relative to the biggest stage. */
    public record StageCount(String label, long count, int percent) {
    }

    public record PayrollSummary(
            boolean hasData,
            String periodLabel,
            int employeesPaid,
            String gross,
            String net,
            String deductions,
            String netChange,
            boolean netUp,
            int awaitingVerify,
            int awaitingApproval,
            int awaitingLock,
            int pendingArrears,
            String pendingArrearsAmount,
            List<TrendBar> trend) {
    }

    public record TrendBar(String label, String amount, int percent, boolean latest) {
    }

    /** A birthday or work anniversary; years is the age or the completed service years. */
    public record PersonEvent(String name, String initials, String dateLabel, int years, String when) {
    }
}
