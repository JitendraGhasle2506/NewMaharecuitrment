package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import com.maharecruitment.gov.in.web.dto.employee.RequestStatusSummary;
import com.maharecruitment.gov.in.web.dto.employee.RequestStatusSummary.Item;

class EmployeeDashboardLeaveTourTemplateTest {

    @Test
    void rendersCountsAndRecentApplications() throws Exception {
        RequestStatusSummary leave = new RequestStatusSummary(3, 1, 1, 1, List.of(
                new Item("Casual Leave", LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 22), "PENDING"),
                new Item("Sick Leave", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), "APPROVED")));
        RequestStatusSummary tour = new RequestStatusSummary(1, 0, 0, 1, List.of(
                new Item("Full Day tour", LocalDate.of(2026, 11, 5), LocalDate.of(2026, 11, 6), "REJECTED")));

        String html = render(leave, tour);

        assertThat(html).contains("Leave status", "Tour status", "Casual Leave", "Sick Leave", "Full Day tour",
                "20 Dec 2026", "3 days", "1 day", "Pending", "Approved", "Rejected",
                "/employee/applyLeave", "/employee/viewTour");
    }

    @Test
    void rendersEmptyStatesWhenNoData() throws Exception {
        assertThat(render(null, RequestStatusSummary.EMPTY))
                .contains("No leave applications yet.", "No tour applications yet.");
    }

    private String render(RequestStatusSummary leave, RequestStatusSummary tour) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/employee/dashboard.html"));
        int start = template.indexOf("<section class=\"employee-lt\"");
        int end = template.indexOf("<section class=\"employee-assets\"", start);

        StringTemplateResolver resolver = new StringTemplateResolver();
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var request = new org.springframework.mock.web.MockHttpServletRequest("GET", "/employee/dashboard");
        var application = org.thymeleaf.web.servlet.JakartaServletWebApplication.buildApplication(
                new org.springframework.mock.web.MockServletContext());
        var context = new org.thymeleaf.context.WebContext(application.buildExchange(request,
                new org.springframework.mock.web.MockHttpServletResponse()));
        context.setVariable("leaveSummary", leave);
        context.setVariable("tourSummary", tour);
        return engine.process(template.substring(start, end), context);
    }
}
