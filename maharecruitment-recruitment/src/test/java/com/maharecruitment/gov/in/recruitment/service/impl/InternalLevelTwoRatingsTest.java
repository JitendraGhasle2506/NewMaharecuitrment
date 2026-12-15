package com.maharecruitment.gov.in.recruitment.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.recruitment.dto.internal.InternalVacancyLevelTwoFeedbackForm;
import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInternalLevelTwoFeedbackEntity;

class InternalLevelTwoRatingsTest {
    @Test
    void validatesAllSevenChoicesAndCountsNoEvidenceAsZero() {
        var form = new InternalVacancyLevelTwoFeedbackForm();
        var ratings = form.getInterviewRatings();
        assertThat(form.isRatingsComplete()).isFalse();
        ratings.setEducation(0);
        ratings.setCommunicationSkills(4);
        ratings.setLearningAbility(3);
        ratings.setFunctionalAbility(4);
        ratings.setDomainKnowledge(3);
        ratings.setTeamWork(4);
        ratings.setLeadershipQualities(6);
        assertThat(form.isRatingsComplete()).isFalse();
        ratings.setLeadershipQualities(3);
        assertThat(form.isRatingsComplete()).isTrue();
        var current = new RecruitmentInternalLevelTwoFeedbackEntity();
        current.setInterviewRatings(ratings);
        assertThat(current.getTotalMarks()).isEqualTo(21);
        assertThat(InternalVacancyLevelTwoWorkflowServiceImpl.averagePanelPercentage(List.of(current))).isEqualTo(60);

        var legacy = new RecruitmentInternalLevelTwoFeedbackEntity();
        legacy.setCommunicationSkillMarks(4);
        legacy.setTechnicalSkillMarks(4);
        legacy.setLeadershipQualityMarks(4);
        legacy.setRelevantExperienceMarks(4);
        assertThat(legacy.getTotalMarks()).isEqualTo(16);
        assertThat(InternalVacancyLevelTwoWorkflowServiceImpl.averagePanelPercentage(List.of(legacy, current)))
                .isEqualTo(70);
    }
}
