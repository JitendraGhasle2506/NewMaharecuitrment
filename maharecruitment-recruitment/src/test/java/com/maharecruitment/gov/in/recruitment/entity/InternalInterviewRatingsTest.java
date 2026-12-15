package com.maharecruitment.gov.in.recruitment.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import com.maharecruitment.gov.in.recruitment.dto.internal.InternalInterviewAssessmentForm;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoEligibility;

class InternalInterviewRatingsTest {
    private InternalInterviewRatings ratings(int score) {
        var ratings = new InternalInterviewRatings();
        ratings.setEducation(score);
        ratings.setCommunicationSkills(score);
        ratings.setLearningAbility(score);
        ratings.setFunctionalAbility(score);
        ratings.setDomainKnowledge(score);
        ratings.setTeamWork(score);
        ratings.setLeadershipQualities(score);
        return ratings;
    }

    @Test
    void explicitNoEvidenceCountsAsZeroAndMissingOrInvalidRatingsAreRejected() {
        var form = new InternalInterviewAssessmentForm();
        assertThat(form.isRatingsComplete()).isFalse();
        var ratings = ratings(0);
        form.setInterviewRatings(ratings);
        assertThat(form.isRatingsComplete()).isTrue();
        assertThat(ratings.normalizedScore()).isZero();
        assertThat(ratings.getRatings()).hasSize(7).allMatch(r -> r.getDisplay().equals("NE"));
        ratings.setTeamWork(6);
        assertThat(form.isRatingsComplete()).isFalse();
        ratings.setTeamWork(-1);
        assertThat(form.isRatingsComplete()).isFalse();
        ratings.setTeamWork(null);
        assertThat(form.isRatingsComplete()).isFalse();
    }

    @Test
    void sharedAndIndividualAssessmentsUseSameStrictThreshold() {
        var ratings = ratings(3);
        var shared = new RecruitmentAssessmentFeedbackEntity();
        var panel = new InternalVacancyPanelAssessmentEntity();
        shared.setInterviewRatings(ratings);
        panel.setInterviewRatings(ratings);
        panel.normalize();
        assertThat(ratings.getTotal()).isEqualTo(21);
        assertThat(panel.getTotalScore()).isEqualByComparingTo("12");
        assertThat(InternalVacancyLevelTwoEligibility.isQualified(shared)).isFalse();
        ratings.setEducation(4);
        panel.normalize();
        assertThat(ratings.getTotal()).isEqualTo(22);
        assertThat(panel.getTotalScore()).isEqualByComparingTo("12.57");
        assertThat(InternalVacancyLevelTwoEligibility.isQualified(shared)).isTrue();
        assertThat(InternalVacancyLevelTwoEligibility.isQualified(panel.getTotalScore())).isTrue();
        ratings = ratings(5);
        assertThat(ratings.normalizedScore()).isEqualByComparingTo("20");
        ratings.setDomainKnowledge(0);
        assertThat(ratings.normalizedScore()).isEqualByComparingTo("17.14");
    }
}
