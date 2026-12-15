package com.maharecruitment.gov.in.recruitment.entity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.Setter;

@Embeddable
@Getter
@Setter
public class InternalInterviewRatings {
    public static final int NO_EVIDENCE = 0;

    @Column(name = "rating_education")
    private Integer education;
    @Column(name = "rating_communication_skills")
    private Integer communicationSkills;
    @Column(name = "rating_learning_ability")
    private Integer learningAbility;
    @Column(name = "rating_functional_ability")
    private Integer functionalAbility;
    @Column(name = "rating_domain_knowledge")
    private Integer domainKnowledge;
    @Column(name = "rating_team_work")
    private Integer teamWork;
    @Column(name = "rating_leadership_qualities")
    private Integer leadershipQualities;

    public record Rating(String label, Integer value) {
        public String getDisplay() {
            return value == null ? "-" : value == NO_EVIDENCE ? "NE" : value.toString();
        }
    }

    public List<Rating> getRatings() {
        return List.of(
                new Rating("Education", education),
                new Rating("Communication Skills", communicationSkills),
                new Rating("Learning Ability", learningAbility),
                new Rating("Functional Ability", functionalAbility),
                new Rating("Domain Knowledge", domainKnowledge),
                new Rating("Team Work", teamWork),
                new Rating("Leadership Qualities", leadershipQualities));
    }

    public boolean isComplete() {
        return getRatings().stream().allMatch(r -> r.value() != null && r.value() >= NO_EVIDENCE && r.value() <= 5);
    }

    public int getTotal() {
        return getRatings().stream().mapToInt(Rating::value).sum();
    }

    // Keep panel averages and eligibility comparable with the original 20-point scale.
    public BigDecimal normalizedScore() {
        if (!isComplete()) {
            throw new IllegalStateException("Incomplete interview ratings");
        }
        return BigDecimal.valueOf(getTotal() * 20L)
                .divide(BigDecimal.valueOf(35), 2, RoundingMode.HALF_UP);
    }
}
