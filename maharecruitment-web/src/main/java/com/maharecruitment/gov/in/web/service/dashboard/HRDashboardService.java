package com.maharecruitment.gov.in.web.service.dashboard;

import java.util.List;
import java.util.Optional;

import com.maharecruitment.gov.in.web.service.dashboard.model.HRAttendanceDetailView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRDashboardView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRTodayAttendanceView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRWingReportView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRWingReportsView;
import com.maharecruitment.gov.in.web.service.dashboard.model.ProjectScopeListItemView;

public interface HRDashboardService {
    HRDashboardView getDashboard();

    HRTodayAttendanceView getTodayAttendance(String grouping);

    default HRAttendanceDetailView getTodayAttendanceDetails(
            String category,
            Long cellId,
            Long designationId,
            Long departmentId,
            int page,
            int size) {
        return getTodayAttendanceDetails(category, null, cellId, designationId, departmentId, page, size);
    }

    /**
     * @param recruitmentType optional INTERNAL / EXTERNAL / MAHAIT filter; blank means all types
     */
    HRAttendanceDetailView getTodayAttendanceDetails(
            String category,
            String recruitmentType,
            Long cellId,
            Long designationId,
            Long departmentId,
            int page,
            int size);

    HRWingReportsView getWingReports();

    List<ProjectScopeListItemView> getExternalProjects();

    Optional<HRWingReportView> getWingReport(Long wingId);
}
