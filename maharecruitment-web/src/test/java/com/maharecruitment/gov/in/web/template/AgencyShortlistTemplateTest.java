package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyShortlistedCandidateProjectSummaryProjection;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInterviewDetailRepository.LevelTwoShortlistEntry;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.PageImpl;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.maharecruitment.gov.in.recruitment.service.model.AgencyShortlistedCandidateProjectView;
import com.maharecruitment.gov.in.recruitment.service.model.AgencyShortlistedCandidateView;

class AgencyShortlistTemplateTest {
    @Test
    void expandsProjectAndSchedulesAgainstCandidatesOwnNotification() throws Exception {
        String html = new ClassPathResource("templates/agency/shortlisted-candidate-project-list.html")
                .getContentAsString(StandardCharsets.UTF_8);
        String section = html.substring(html.indexOf("<section>"), html.indexOf("</section>") + 10);
        var servlet = new MockServletContext();
        var context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                .buildExchange(new MockHttpServletRequest(servlet), new MockHttpServletResponse()));
        var engine = new SpringTemplateEngine();
        context.setVariable("_csrf", Map.of("parameterName", "_csrf", "token", "test"));
        var vacancy = mock(AgencyShortlistedCandidateProjectSummaryProjection.class);
        when(vacancy.getVacancyId()).thenReturn(9L);
        when(vacancy.getDesignationName()).thenReturn("Trainer");
        when(vacancy.getLevelName()).thenReturn("Level 1");
        when(vacancy.getNotificationStatus()).thenReturn("IN_PROGRESS");
        when(vacancy.getShortlistedCandidatesCount()).thenReturn(2L);
        when(vacancy.getScheduledCount()).thenReturn(1L);
        var qualified = mock(LevelTwoShortlistEntry.class);
        when(qualified.getVacancyId()).thenReturn(9L);
        var scheduledL2 = mock(LevelTwoShortlistEntry.class);
        when(scheduledL2.getVacancyId()).thenReturn(9L);
        when(scheduledL2.getInterviewDateTime()).thenReturn(java.time.LocalDateTime.of(2026, 12, 16, 10, 0));
        var project = AgencyShortlistedCandidateProjectView.builder()
                .levelTwoCandidates(Map.of(46L, qualified, 48L, scheduledL2))
                .vacancies(List.of(vacancy))
                .recruitmentNotificationId(11L).projectName("Cloud").shortlistedCandidatesCount(2L).build();
        assertThat(project.levelTwoIds(false)).containsExactly(46L);
        assertThat(project.levelTwoIds(true)).containsExactly(48L);
        assertThat(project.levelTwoCount(9L, true)).isOne();
        assertThat(project.levelTwoCount(9L, false)).isOne();
        context.setVariable("shortlistedProjects", List.of(project));
        String collapsed = engine.process(section, context);
        assertThat(collapsed).contains("Cloud", "Shortlisted", "Interview Scheduled", "shortlisted-candidates?open=11",
                "Trainer", "Level 1", "vacancyId=9", "scheduled=true", "scheduled=false", "L2 Qualified", "levelTwo=true",
                "L1 Sch", "L2 Sch", "stage=L2_SCHEDULED")
                .doesNotContain("Request ID", "Latest Shortlisted On", "Back to Projects");
        var candidates = List.of(AgencyShortlistedCandidateView.builder().candidateName("Test Candidate")
                .candidateStatus(com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT)
                .recruitmentNotificationId(22L).recruitmentInterviewDetailId(45L).build());
        context.setVariable("vacancyId", 9L);
        context.setVariable("selectedProject", project);
        context.setVariable("scheduled", false);
        context.setVariable("expandedShortlistedCandidates", candidates);
        context.setVariable("candidatePage", new PageImpl<>(candidates));
        context.setVariable("searchTerm", "");
        assertThat(engine.process(section, context)).contains("Test Candidate",
                "data-schedule-url=\"/agency/shortlisted-candidates/22/candidates/45/schedule-interview\"");
        var selected = List.of(AgencyShortlistedCandidateView.builder().candidateName("Selected Candidate")
                .recruitmentNotificationId(22L).levelOneReportAvailable(true).levelTwoReportAvailable(true)
                .resumeFilePath("resume.pdf")
                .recruitmentInterviewDetailId(47L).finalDecisionStatus("SELECTED").build());
        context.setVariable("expandedShortlistedCandidates", selected);
        context.setVariable("candidatePage", new PageImpl<>(selected));
        context.setVariable("scheduled", null);
        context.setVariable("stage", "SELECTED");
        assertThat(engine.process(section, context)).contains("/agency/internal-assessments/22/candidates/47#l1-report",
                "/agency/internal-assessments/22/candidates/47#l2-report", "fa-eye", "View resume", "Back to Projects", "Cloud", "Trainer", "Selected candidates", "/agency/onboarding/pre/47")
                .doesNotContain("Column key", "Back to Notifications", "data-schedule-url");
        var l2 = List.of(AgencyShortlistedCandidateView.builder().candidateName("Qualified Candidate")
                .recruitmentNotificationId(22L).recruitmentInterviewDetailId(46L).assessmentSubmitted(true).build());
        context.setVariable("expandedShortlistedCandidates", l2);
        context.setVariable("candidatePage", new PageImpl<>(l2));
        context.setVariable("levelTwo", true);
        assertThat(engine.process(section, context)).contains("Qualified for Round L2", "Qualified Candidate",
                "Schedule L2", "/agency/internal-assessments/22/candidates/46").doesNotContain("data-schedule-url");
    }
}
