package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.recruitment.service.model.AgencySelectedCandidateView;

class AgencyPreOnboardingMenuTest {
    @Test
    void rendersCandidateLinks() throws Exception {
        var servlet = new MockServletContext();
        var request = new MockHttpServletRequest(servlet);
        var context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                .buildExchange(request, new MockHttpServletResponse()));
        var engine = new SpringTemplateEngine();

        String html = new ClassPathResource("templates/agency/pre-onboarding-list.html")
                .getContentAsString(StandardCharsets.UTF_8);
        String section = html.substring(html.indexOf("<section>"), html.indexOf("</section>") + 10);
        context.setVariable("candidates", List.of(
                AgencySelectedCandidateView.builder().recruitmentInterviewDetailId(72L).build(),
                AgencySelectedCandidateView.builder().recruitmentInterviewDetailId(73L).preOnboardingCompleted(true).build()));
        assertThat(engine.process(section, context)).contains("/agency/onboarding/pre/72", "Fill", "Pending",
                "/agency/onboarding/pre/73", "Edit", "Submitted");
    }
}
