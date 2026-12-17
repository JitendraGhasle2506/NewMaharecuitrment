package com.maharecruitment.gov.in.web.service.dashboard;

import org.springframework.security.core.Authentication;

import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView;

public interface HRDashboardInsightsService {

    /** Payroll figures are included only when the user holds a payroll view permission. */
    HRInsightsView getInsights(Authentication authentication);
}
