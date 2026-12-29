package com.maharecruitment.gov.in.web.controller.agency;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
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
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport;

class AgencyLeaveApprovalReportPageTest {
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
            var request = new MockHttpServletRequest(servlet, "GET", "/maharecruitment/agency/leave-approval-report");
            request.setContextPath("/maharecruitment");
            var response = new MockHttpServletResponse();
            view.render(model, request, response);
            assertThat(response.getContentAsString()).contains(
                    "action=\"/maharecruitment/agency/leave-approval-report/download/pdf\"",
                    "name=\"employeeIds\"", "value=\"11\"", "Example Employee", "Manager", "Finance",
                    "data-employee-type=\"INTERNAL\"", "autocomplete=\"off\"", "December", "2026");
        }
    }
}
