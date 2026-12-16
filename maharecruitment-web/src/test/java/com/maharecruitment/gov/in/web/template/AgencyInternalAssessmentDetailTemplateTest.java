package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import com.maharecruitment.gov.in.recruitment.entity.InternalInterviewRatings;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyInternalAssessmentDetailView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyInternalAssessmentDetailView.PanelScore;

class AgencyInternalAssessmentDetailTemplateTest {

    @Test
    void showsPanelScoresAndHandlesLegacyAndMissingReports() throws IOException {
        String html = new ClassPathResource("templates/agency/internal-assessment-detail.html")
                .getContentAsString(StandardCharsets.UTF_8);
        int start = html.indexOf("<div id=\"l2-report\"");
        String report = html.substring(start, html.indexOf("<div class=\"section-card\">", start));
        var ratings = new InternalInterviewRatings();
        ratings.setEducation(5);
        ratings.setCommunicationSkills(0);
        var context = new Context();
        var engine = new SpringTemplateEngine();
        context.setVariable("detail", AgencyInternalAssessmentDetailView.builder().candidateName("Test Candidate")
                .levelTwoReports(List.of(new PanelScore(ratings, 5, 35), new PanelScore(null, 14, 20))).build());
        assertThat(engine.process(report, context)).contains("Panel 1", "Panel 2", "Test Candidate",
                ">5<", ">NE<", "5 / 35", "14 / 20", "Only the total score", "Leadership");
        context.setVariable("detail", AgencyInternalAssessmentDetailView.builder().levelTwoReports(List.of()).build());
        assertThat(engine.process(report, context)).isBlank();
    }

    @Test
    void agencyDetailDoesNotRenderPanelIdentities() throws IOException {
        String template = new ClassPathResource("templates/agency/internal-assessment-detail.html")
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(template)
                .contains("'Panel ' + assessmentStat.count")
                .doesNotContain("assessmentItem.assessorName")
                .doesNotContain("assessmentItem.assessorType")
                .doesNotContain("detail.assessment.interviewAuthority")
                .doesNotContain("detail.assessment.panelMembers")
                .doesNotContain("member.panelMemberName");
    }
}
