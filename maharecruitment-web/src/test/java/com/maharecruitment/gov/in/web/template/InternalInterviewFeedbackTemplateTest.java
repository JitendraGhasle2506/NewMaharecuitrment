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
import org.thymeleaf.spring6.context.webmvc.SpringWebMvcThymeleafRequestContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.recruitment.dto.internal.InternalInterviewAssessmentForm;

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
        var servlet = new MockServletContext();
        try (var app = new StaticWebApplicationContext()) {
            app.setServletContext(servlet);
            app.refresh();
            servlet.setAttribute(StaticWebApplicationContext.ROOT_WEB_APPLICATION_CONTEXT_ATTRIBUTE, app);
            var request = new MockHttpServletRequest(servlet);
            var response = new MockHttpServletResponse();
            var context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                    .buildExchange(request, response));
            var model = Map.<String, Object>of("assessmentForm", form);
            context.setVariables(model);
            context.setVariable("thymeleafRequestContext", new SpringWebMvcThymeleafRequestContext(
                    new RequestContext(request, response, servlet, model), request));
            String rendered = new SpringTemplateEngine().process(markup, context);
            assertThat(rendered).containsSubsequence("Education", "Communication Skills", "Learning Ability",
                    "Functional Ability", "Domain Knowledge", "Team Work", "Leadership Qualities")
                    .contains("No Evidence", "selected=\"selected\">NE", "name=\"interviewRatings.teamWork\"")
                    .doesNotContain("Technical Skills", "Relevant Experience");
            assertThat(rendered.split("<select ").length - 1).isEqualTo(7);
        }
    }
}
