package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import com.maharecruitment.gov.in.web.service.dashboard.model.DepartmentOnboardingView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRAttendanceSummaryView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRCalendarHighlightsView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRCurrentCalendarEntryView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRDashboardView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRInsightsView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRWingDirectoryItemView;
import com.maharecruitment.gov.in.web.service.dashboard.model.HRUpcomingHolidayView;
import com.maharecruitment.gov.in.web.service.dashboard.model.ProjectScopeListItemView;

class HRDashboardTemplateTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 9);

    private static final Path DASHBOARD_TEMPLATE_PATH = Path.of(
            "src/main/resources/templates/hr/hr_dashboard.html");

    @Test
    void summaryCardsAndSectionsRenderDashboardValues() throws Exception {
        String rendered = render(new HRDashboardView(
                9, 4, 5, 6, 30, 15, 5, 50, 40, 10, 22, 8, 10, 80,
                new HRAttendanceSummaryView(38, 10, 20, 6, 2),
                3, 7, 12, 60, 40,
                List.of(new DepartmentOnboardingView("Finance Department", 5, 10)),
                List.of(new ProjectScopeListItemView("INT-1", "Internal Portal")),
                List.of(new ProjectScopeListItemView("EXT-1", "External Portal")),
                new HRCalendarHighlightsView(
                        TODAY,
                        TODAY.plusDays(10),
                        List.of(
                                new HRCurrentCalendarEntryView(
                                        1L, "Current Celebration", "Event", TODAY.minusDays(1),
                                        TODAY.plusDays(1), "Cultural celebration",
                                        List.of("ZmVzdGl2YWwuanBn", "c2Vjb25kLmpwZw=="), -1),
                                new HRCurrentCalendarEntryView(
                                        2L, "Navratri Celebration", "Festival", TODAY.plusDays(2),
                                        TODAY.plusDays(4), "Festival celebration", List.of(), 2)),
                        List.of(new HRUpcomingHolidayView(2L, "Dussehra", TODAY.plusDays(3), 3)))));

        assertThat(rendered)
                .contains("Total Employees")
                .contains("Internal Employees")
                .contains("External Employees")
                .contains("MAHAIT Employees")
                .contains("Onboarded This Month")
                .contains("Total Cells")
                .contains("Present Today")
                .contains("/ 35")
                .contains("86% attendance")
                .contains("width:86%")
                .contains("Team Hierarchy")
                .contains("Today's Attendance")
                .contains("hrAttendanceBreakdown")
                .doesNotContain("<h4>Attendance Today</h4>")
                .doesNotContain("attendance-panel-grid")
                .doesNotContain("Internal Portal", "External Portal", "Employees by department")
                .contains("Absent Today", "Employee mix", "Attendance today", "Check-in timing")
                .doesNotContain("Net Payroll", "Total Projects", "Payroll overview")
                .contains("Calendar Highlights")
                .contains("Events &amp; Festivals")
                .contains("Navratri Celebration")
                .contains("class=\"hrd-event-background\"")
                .contains("documents/view?path=ZmVzdGl2YWwuanBn")
                .contains("documents/view?path=c2Vjb25kLmpwZw==")
                .contains("data-event-previous")
                .contains("data-event-next")
                .contains("data-photo-slide=\"1\"")
                .contains("Upcoming Holidays")
                .contains("Dussehra")
                .contains("In 3 days");
    }

    @Test
    void emptyCalendarShowsUpcomingEventAndHolidayMessages() throws Exception {
        String rendered = render(new HRDashboardView(
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                new HRAttendanceSummaryView(0, 0, 0, 0, 0),
                0, 0, 0, 0, 0,
                List.of(), List.of(), List.of(),
                new HRCalendarHighlightsView(TODAY, TODAY.plusDays(10), List.of(), List.of())));

        assertThat(rendered)
                .contains("No event or festival in the next 10 days")
                .contains("No holiday in the next 10 days");
    }

    @Test
    void dashboardKeepsEmployeeAndAttendanceBreakdownsWithoutProjectControls() throws Exception {
        String template = Files.readString(DASHBOARD_TEMPLATE_PATH);

        assertThat(template)
                .contains("th:href=\"@{/hr/employee-hierarchy}\"")
                .contains("id=\"hrEmployeeBreakdownToggle\"")
                .contains("aria-controls=\"hrEmployeeBreakdown\"")
                .contains("id=\"hrEmployeeBreakdown\"")
                .doesNotContain("hrProjectScopePanel", "data-project-scope", "data-project-list")
                .contains("id=\"hrAttendanceBreakdown\"")
                .contains("category='PRESENT',recruitmentType='MAHAIT'")
                .contains("category='ABSENT',recruitmentType='EXTERNAL'");
    }

    @Test
    void insightsPayrollRecruitmentAndWingsRender() throws Exception {
        HRInsightsView.PayrollSummary payroll = new HRInsightsView.PayrollSummary(true, "Nov 2026", 40, "\u20B94.00 L",
                "\u20B93.50 L", "\u20B950000", "+2.0% vs Oct 2026", true, 1, 2, 3, 4, "\u20B920000",
                List.of(new HRInsightsView.TrendBar("Oct 2026", "\u20B93.40 L", 90, false),
                        new HRInsightsView.TrendBar("Nov 2026", "\u20B93.50 L", 100, true)));
        HRInsightsView insights = new HRInsightsView(
                List.of(new HRInsightsView.ActionItem("Department requests awaiting HR", 3, "/hr/department-requests",
                        "red", "fa-solid fa-inbox")),
                List.of(new HRInsightsView.StageCount("Completed", 5, 100)),
                List.of(new HRInsightsView.StageCount("Open", 2, 40)),
                List.of(new HRInsightsView.StageCount("Shortlisted", 1, 20)),
                1, 2, 3, 4, 5, 6, payroll,
                List.of(new HRInsightsView.PersonEvent("Asha Patil", "AP", "10 Oct", 30, "Tomorrow")),
                List.of(new HRInsightsView.PersonEvent("Ravi Kale", "RK", "12 Oct", 3, "In 3 days")));
        String rendered = render(new HRDashboardView(
                9, 4, 5, 6, 30, 15, 5, 50, 40, 10, 22, 8, 10, 80,
                new HRAttendanceSummaryView(38, 10, 20, 6, 2),
                3, 7, 12, 60, 40,
                List.of(new DepartmentOnboardingView("Finance Department", 5, 5)),
                List.of(), List.of(),
                new HRCalendarHighlightsView(TODAY, TODAY.plusDays(10), List.of(), List.of())),
                insights,
                List.of(new HRWingDirectoryItemView(1L, "Wing A", 3, 2, 20)));

        assertThat(rendered)
                .contains("Needs your attention", "Department requests awaiting HR")
                .contains("Hiring pipeline", "Candidate funnel", "Shortlisted")
                .contains("Payroll overview", "Nov 2026", "+2.0% vs Oct 2026")
                .contains("Asha Patil", "Ravi Kale", "Wing A");
    }

    private String render(HRDashboardView dashboard) throws Exception {
        return render(dashboard, null, null);
    }

    private String render(HRDashboardView dashboard, HRInsightsView insights, List<HRWingDirectoryItemView> wings)
            throws Exception {
        String template = Files.readString(DASHBOARD_TEMPLATE_PATH)
                .replaceAll("(?s)<!--.*?-->", "")
                .replace(
                        "th:src=\"@{/documents/view(path=${photoToken})}\"",
                        "th:src=\"${'/documents/view?path=' + photoToken}\"");
        int start = template.indexOf("<th:block th:with=\"staffTotal");
        int end = template.lastIndexOf("</th:block>", template.indexOf("<script>", start));
        String page = template.substring(start, end)
                .replaceAll("\\s+th:href=\"[^\"]+\"", "");

        StringTemplateResolver resolver = new StringTemplateResolver();
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        Context context = new Context();
        context.setVariable("dashboard", dashboard);
        context.setVariable("insights", insights);
        context.setVariable("wings", wings);
        return engine.process(page, context);
    }
}
