package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.context.support.StaticWebApplicationContext;
import org.springframework.web.servlet.support.RequestContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.spring6.context.webmvc.SpringWebMvcThymeleafRequestContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.recruitment.dto.internal.InternalInterviewAssessmentForm;
import com.maharecruitment.gov.in.recruitment.dto.internal.InternalVacancyLevelTwoFeedbackForm;

class InternalInterviewFeedbackTemplateTest {
    @Test
    void rendersAllSevenChoicesAndRestoresNoEvidence() throws Exception {
        String html = new ClassPathResource("templates/interview-authority/internal-vacancy-feedback-form.html")
                .getContentAsString(StandardCharsets.UTF_8);
        int start = html.lastIndexOf("<div", html.indexOf("Rating Instructions"));
        int end = html.indexOf("</table>", html.indexOf("Interview Feedback Marking")) + 8;
        String markup = "<form th:object=\"${assessmentForm}\">" + html.substring(start, end) + "</div></form>";
        var form = new InternalInterviewAssessmentForm();
        form.getInterviewRatings().setEducation(0);
        verifyRatings(markup, "assessmentForm", form);
    }

    @Test
    void rendersLevelTwoRatingsWithSharedInstructions() throws Exception {
        String html = new ClassPathResource("templates/panel/internal-vacancy-level-two-detail.html")
                .getContentAsString(StandardCharsets.UTF_8);
        int start = html.indexOf("<div class=\"alert alert-danger\"", html.indexOf("Submit Round L2 Feedback"));
        int end = html.indexOf("<div class=\"row g-3 mt-2\">", start);
        var form = new InternalVacancyLevelTwoFeedbackForm();
        form.getInterviewRatings().setEducation(0);
        verifyRatings("<form th:object=\"${feedbackForm}\">" + html.substring(start, end) + "</form>",
                "feedbackForm", form);
    }

    private void verifyRatings(String markup, String name, Object form) {
        var servlet = new MockServletContext();
        try (var app = new StaticWebApplicationContext()) {
            app.setServletContext(servlet);
            app.refresh();
            servlet.setAttribute(StaticWebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, app);
            var request = new MockHttpServletRequest(servlet);
            var response = new MockHttpServletResponse();
            var context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                    .buildExchange(request, response));
            var model = Map.<String, Object>of(name, form);
            context.setVariables(model);
            context.setVariable("thymeleafRequestContext", new SpringWebMvcThymeleafRequestContext(
                    new RequestContext(request, response, servlet, model), request));
            var engine = new SpringTemplateEngine();
            var templates = new ClassLoaderTemplateResolver();
            templates.setPrefix("templates/");
            templates.setSuffix(".html");
            templates.setOrder(1);
            templates.getResolvablePatternSpec().addPattern("interview-authority/*");
            engine.addTemplateResolver(templates);
            var inline = new StringTemplateResolver();
            inline.setOrder(2);
            engine.addTemplateResolver(inline);
            String rendered = engine.process(markup, context);
            assertThat(rendered).containsSubsequence("Education", "Communication Skills", "Learning Ability",
                    "Functional Ability", "Domain Knowledge", "Team Work", "Leadership Qualities")
                    .contains("No Evidence", "selected=\"selected\">NE", "name=\"interviewRatings.teamWork\"")
                    .doesNotContain("Technical Skills", "Relevant Experience");
            assertThat(rendered.split("<select ").length - 1).isEqualTo(7);
        }
    }
}
