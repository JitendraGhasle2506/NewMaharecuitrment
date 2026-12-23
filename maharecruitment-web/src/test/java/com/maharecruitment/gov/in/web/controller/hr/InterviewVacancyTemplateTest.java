package com.maharecruitment.gov.in.web.controller.hr;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

class InterviewVacancyTemplateTest {
    @Test
    void rendersSummaryStageLinksAndEmptyState() throws Exception {
        String template = new org.springframework.core.io.ClassPathResource(
                "templates/interview-authority/internal-vacancy-request-list.html")
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8)
                .replaceAll("th:replace=\"[^\"]*\"", "");
        var request = new MockHttpServletRequest("GET", "/portal/interview-authority/internal-vacancies");
        request.setContextPath("/portal");
        var app = JakartaServletWebApplication.buildApplication(new MockServletContext());
        var context = new WebContext(app.buildExchange(request, new MockHttpServletResponse()));
        var summary = Map.of("requestId", "REQ-1", "designationNames", "Senior software engineer",
                "projectName", "Technology " + "LongProjectName".repeat(5), "totalCandidates", 12L,
                "pendingReviewCandidates", 3L, "shortlistedCandidates", 7L, "rejectedCandidates", 2L,
                "interviewScheduledCandidates", 2L, "feedbackSubmittedCandidates", 1L,
                "latestSubmittedAt", java.time.LocalDateTime.of(2026, 12, 1, 10, 30));
        var second = new java.util.HashMap<>(summary);
        second.put("designationNames", "Analyst");
        second.put("requestId", "REQ-2");
        context.setVariable("requestSummaries", List.of(summary, second));
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        String html = engine.process(template, context);
        assertThat(html).contains("/portal/interview-authority/internal-vacancies/request/REQ-1/candidates",
                "filter=all", "filter=pending", "filter=shortlisted", "filter=rejected", "filter=scheduled",
                "filter=feedback", "Analyst", "/portal/js/interview-vacancies.js");
        Files.writeString(Path.of("target/interview-vacancies-preview.html"), html);
        context.setVariable("requestSummaries", List.of());
        assertThat(engine.process(template, context)).contains("No assigned requests yet");
    }
}
