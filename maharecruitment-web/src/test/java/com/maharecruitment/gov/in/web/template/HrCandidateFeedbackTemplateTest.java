package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.recruitment.entity.InternalInterviewRatings;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyAssessmentView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyCandidateListView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyConsolidatedAssessmentView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancySubmittedCandidateView;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoProgress;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoWorkflowStatus;

class HrCandidateFeedbackTemplateTest {
    private final SpringTemplateEngine engine = new SpringTemplateEngine();
    private final MockServletContext servlet = new MockServletContext();
    private final WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
            .buildExchange(new MockHttpServletRequest(servlet), new MockHttpServletResponse()));

    @Test
    void showsCandidateActionsWithSubmissionProgress() throws Exception {
        String page = new ClassPathResource("templates/hr/internal-vacancy-candidate-list.html")
                .getContentAsString(StandardCharsets.UTF_8);
        var candidate = InternalVacancySubmittedCandidateView.builder().candidateName("Candidate A")
                .recruitmentInterviewDetailId(72L).assignedAuthorityCount(3).remainingFeedbackCount(2)
                .submittedAssessmentCount(1L).interviewConducted(true).interviewDateTime(LocalDateTime.now())
                .averagePanelScore(new BigDecimal("14.86")).resumeFilePath("resume.pdf").build();
        context.setVariable("candidateListView", InternalVacancyCandidateListView.builder()
                .candidates(List.of(candidate)).feedbackSubmittedCandidates(1L).build());
        String rendered = engine.process(page.substring(page.indexOf("<section"), page.indexOf("</section>") + 10), context);
        assertThat(rendered).contains("Candidate A", "L1 · Conducted", "Remaining", "14.86 / 20", "View L1 feedback",
                "View resume", "data-interview-id=\"72\"").doesNotContain("Completion unconfirmed");
    }

    @Test
    void showsLevelTwoAndRetainsAccessToLevelOneFeedback() throws Exception {
        String page = new ClassPathResource("templates/hr/internal-vacancy-candidate-list.html")
                .getContentAsString(StandardCharsets.UTF_8);
        String section = page.substring(page.indexOf("<section"), page.indexOf("</section>") + 10);
        var candidate = InternalVacancySubmittedCandidateView.builder().candidateName("Candidate B")
                .recruitmentInterviewDetailId(72L).submittedAssessmentCount(2L).levelTwoQualified(true)
                .interviewConducted(true).averagePanelScore(new BigDecimal("16.00"));
        var list = InternalVacancyCandidateListView.builder();
        context.setVariable("candidateListView", list.candidates(List.of(candidate.build())).build());
        assertThat(engine.process(section, context)).contains("L2 · Qualified", "View L1 feedback");
        var date = LocalDateTime.of(2026, 12, 17, 10, 0);
        candidate.levelTwo(new InternalVacancyLevelTwoProgress(72L, InternalVacancyLevelTwoWorkflowStatus.L2_SCHEDULED,
                date, null, 3, 0, 3));
        context.setVariable("candidateListView", list.candidates(List.of(candidate.build())).build());
        assertThat(engine.process(section, context)).contains("L2 · Scheduled", "L2 feedback pending", "View L2 details")
                .doesNotContain("View L2 feedback");
        candidate.levelTwo(new InternalVacancyLevelTwoProgress(72L, InternalVacancyLevelTwoWorkflowStatus.L2_UNDER_HR_REVIEW,
                date, null, 3, 1, 2));
        context.setVariable("candidateListView", list.candidates(List.of(candidate.build())).build());
        assertThat(engine.process(section, context)).contains("L2 · Conducted", "L2 feedback available",
                "View L1 feedback", "View L2 feedback", "/hr/internal-vacancies/level-two/72");
    }

    @Test
    void distinguishesAssignedAuthoritiesFromMinimumAndDisplaysBothRatingFormats() throws Exception {
        String page = new ClassPathResource("templates/hr/fragments/internal-vacancy-assessment-modal-content.html")
                .getContentAsString(StandardCharsets.UTF_8);
        String fragment = page.substring(page.indexOf("<div"), page.indexOf("<div th:fragment=\"errorContent"));
        var ratings = new InternalInterviewRatings();
        ratings.setEducation(5);
        ratings.setCommunicationSkills(5);
        ratings.setLearningAbility(3);
        ratings.setFunctionalAbility(4);
        ratings.setDomainKnowledge(3);
        ratings.setTeamWork(3);
        ratings.setLeadershipQualities(3);
        var assessment = InternalVacancyAssessmentView.builder().interviewRatings(ratings)
                .assessorName("Panel member A").totalScore(ratings.normalizedScore()).build();
        var panel = InternalVacancyConsolidatedAssessmentView.builder().totalPanels(3).submittedAssessments(1)
                .remainingAssessments(2).averageScore(ratings.normalizedScore()).individualAssessments(List.of(assessment));
        context.setVariable("consolidatedAssessment", panel.build());
        assertThat(engine.process(fragment, context)).contains("3 assigned", "1 submitted", "2 remaining",
                "26 / 35", "14.86 / 20", "Awaiting feedback", "Domain Knowledge").doesNotContain("Technical Skills");
        var legacy = InternalVacancyAssessmentView.builder().technicalScore(BigDecimal.valueOf(4))
                .totalScore(BigDecimal.valueOf(15)).remarks("Detailed remarks").build();
        context.setVariable("consolidatedAssessment", panel.submittedAssessments(2).remainingAssessments(1)
                .individualAssessments(List.of(assessment, legacy)).isSelectionCriteriaMet(true).build());
        assertThat(engine.process(fragment, context)).contains("Technical Skills", "Eligible", "Detailed remarks",
                "1 remaining").doesNotContain("Awaiting feedback");
    }
}
