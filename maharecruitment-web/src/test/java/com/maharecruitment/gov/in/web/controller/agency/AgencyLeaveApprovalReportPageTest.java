package com.maharecruitment.gov.in.web.controller.agency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafView;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalPdfGenerator;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalReportService;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalReportService.AgencyOption;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport;
import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;

class AgencyLeaveApprovalReportPageTest {
    @Configuration(proxyBeanMethods = false)
    @EnableMethodSecurity
    static class SecuredConfig {
        @Bean AgencyLeaveApprovalReportService reports() { return mock(AgencyLeaveApprovalReportService.class); }
        @Bean AgencyLeaveApprovalReportController controller(AgencyLeaveApprovalReportService reports) {
            return new AgencyLeaveApprovalReportController(reports, new AgencyLeaveApprovalPdfGenerator());
        }
    }
    private static class TemplateView extends ThymeleafView {
        TemplateView(SpringTemplateEngine engine) { setTemplateEngine(engine); setLocale(Locale.ENGLISH); }
    }

    @Test
    void rendersScopedMultiEmployeeSelectionAndContextAwareDownload() throws Exception {
        var service = mock(AgencyLeaveApprovalReportService.class);
        var report = new AgencyLeaveApprovalReport("Example Agency", YearMonth.of(2026, 12), List.of(
                new AgencyLeaveApprovalReport.Employee(11L, "E11", "Example Employee", "Manager",
                        "INTERNAL", "Finance", List.of())));
        when(service.selectionPage("agency@example.test")).thenReturn(report);
        var controller = new AgencyLeaveApprovalReportController(service, new AgencyLeaveApprovalPdfGenerator());
        var model = new ExtendedModelMap();
        assertThat(controller.page(model, () -> "agency@example.test", new RedirectAttributesModelMap()))
                .isEqualTo("agency/leave-approval-report");
        assertThat(render(model, "/agency/leave-approval-report")).contains(
                "action=\"/maharecruitment/agency/leave-approval-report/download/pdf\"",
                "name=\"employeeIds\"", "value=\"11\"", "Example Employee", "Manager", "Finance",
                "data-employee-type=\"INTERNAL\"", "autocomplete=\"off\"", "December", "2026")
                .doesNotContain("id=\"leaveAgencyFilter\"", "name=\"agencyId\"");
    }

    @Test
    void hrPageShowsAgencyFilterAndPostsLoadedAgencyWithSelectedEmployees() throws Exception {
        var service = mock(AgencyLeaveApprovalReportService.class);
        var report = new AgencyLeaveApprovalReport("Selected Agency", YearMonth.of(2026, 12), List.of(
                new AgencyLeaveApprovalReport.Employee(11L, "E11", "Example Employee", "Manager", "INTERNAL", "Finance", List.of())));
        when(service.hrSelectionPage(7L)).thenReturn(report);
        when(service.hrAgencies()).thenReturn(List.of(new AgencyOption(7L, "Selected Agency"), new AgencyOption(8L, "Other Agency")));
        var controller = new AgencyLeaveApprovalReportController(service, new AgencyLeaveApprovalPdfGenerator());
        var model = new ExtendedModelMap();
        assertThat(controller.hrPage(7L, model, new RedirectAttributesModelMap())).isEqualTo("agency/leave-approval-report");
        assertThat(render(model, "/hr/leave-approval-report")).contains(
                "action=\"/maharecruitment/hr/leave-approval-report\"",
                "action=\"/maharecruitment/hr/leave-approval-report/download/pdf\"",
                "name=\"agencyId\" value=\"7\"", "Selected Agency", "Other Agency",
                "Example Employee", "Select all agency employees")
                .doesNotContain("/maharecruitment/agency/attendance-report");
        when(service.buildForHrAgency(7L, 12, 2026, List.of(11L))).thenReturn(report);
        assertThat(controller.hrDownload(7L, 12, 2026, List.of(11L)).getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(service).buildForHrAgency(7L, 12, 2026, List.of(11L));
        when(service.buildForHrAgency(7L, 12, 2026, List.of(99L)))
                .thenThrow(new RecruitmentNotificationException("Outside selected agency"));
        assertThat(controller.hrDownload(7L, 12, 2026, List.of(99L)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void hrPageWithNoAgencyPromptsForSelection() throws Exception {
        var service = mock(AgencyLeaveApprovalReportService.class);
        when(service.hrSelectionPage(null)).thenReturn(new AgencyLeaveApprovalReport("Select an agency", YearMonth.of(2026, 12), List.of()));
        when(service.hrAgencies()).thenReturn(List.of(new AgencyOption(7L, "Selected Agency")));
        var model = new ExtendedModelMap();
        var controller = new AgencyLeaveApprovalReportController(service, new AgencyLeaveApprovalPdfGenerator());
        assertThat(controller.hrPage(null, model, new RedirectAttributesModelMap())).isEqualTo("agency/leave-approval-report");
        assertThat(render(model, "/hr/leave-approval-report")).contains("Select an agency to load employees.", "Selected Agency")
                .doesNotContain("name=\"employeeIds\"");
    }

    @Test
    void nonHrRolesCannotAccessHrPageOrDownload() {
        try (var context = new AnnotationConfigApplicationContext(SecuredConfig.class)) {
            var controller = context.getBean(AgencyLeaveApprovalReportController.class);
            for (String role : List.of("ROLE_AGENCY", "ROLE_EMPLOYEE", "ROLE_HOD", "ROLE_ADMIN")) {
                SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                        "user", null, List.of(new SimpleGrantedAuthority(role))));
                assertThatThrownBy(() -> controller.hrPage(7L, new ExtendedModelMap(), new RedirectAttributesModelMap()))
                        .isInstanceOf(AccessDeniedException.class);
                assertThatThrownBy(() -> controller.hrDownload(7L, 12, 2026, List.of(11L)))
                        .isInstanceOf(AccessDeniedException.class);
            }
            verifyNoInteractions(context.getBean(AgencyLeaveApprovalReportService.class));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private static String render(ExtendedModelMap model, String path) throws Exception {
        String template = Files.readString(Path.of("src/main/resources/templates/agency/leave-approval-report.html"))
                .replaceAll("th:replace=\"[^\"]*\"", "");
        var servlet = new MockServletContext();
        try (var application = new StaticWebApplicationContext()) {
            application.setServletContext(servlet);
            application.refresh();
            servlet.setAttribute(WebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, application);
            var engine = new SpringTemplateEngine();
            engine.setTemplateResolver(new StringTemplateResolver());
            var view = new TemplateView(engine);
            view.setApplicationContext(application);
            view.setTemplateName(template);
            var request = new MockHttpServletRequest(servlet, "GET", "/maharecruitment" + path);
            request.setContextPath("/maharecruitment");
            var response = new MockHttpServletResponse();
            view.render(model, request, response);
            return response.getContentAsString();
        }
    }
}
