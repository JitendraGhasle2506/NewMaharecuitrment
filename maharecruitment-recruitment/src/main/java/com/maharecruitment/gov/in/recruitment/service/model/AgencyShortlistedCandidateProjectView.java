package com.maharecruitment.gov.in.recruitment.service.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import com.maharecruitment.gov.in.recruitment.repository.RecruitmentInterviewDetailRepository.LevelTwoShortlistEntry;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyShortlistedCandidateProjectSummaryProjection;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AgencyShortlistedCandidateProjectView {

    private Long recruitmentNotificationId;
    private List<Long> notificationIds;
    @Builder.Default
    private Map<Long, LevelTwoShortlistEntry> levelTwoCandidates = Map.of();

    public long levelTwoCount(Long vacancyId, boolean scheduled) {
        return levelTwoCandidates.values().stream()
                .filter(entry -> entry.getVacancyId().equals(vacancyId))
                .filter(entry -> (entry.getInterviewDateTime() != null) == scheduled)
                .count();
    }

    public List<Long> levelTwoIds(boolean scheduled) {
        return levelTwoCandidates.entrySet().stream()
                .filter(entry -> (entry.getValue().getInterviewDateTime() != null) == scheduled)
                .map(Map.Entry::getKey)
                .toList();
    }
    private List<AgencyShortlistedCandidateProjectSummaryProjection> vacancies;
    private String requestId;
    private String projectName;
    private Long shortlistedCandidatesCount;
    private LocalDateTime latestShortlistedAt;
}
