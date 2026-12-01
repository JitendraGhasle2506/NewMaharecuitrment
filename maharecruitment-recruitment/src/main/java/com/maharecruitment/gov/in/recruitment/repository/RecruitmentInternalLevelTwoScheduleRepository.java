package com.maharecruitment.gov.in.recruitment.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInternalLevelTwoScheduleEntity;

@Repository
public interface RecruitmentInternalLevelTwoScheduleRepository
        extends JpaRepository<RecruitmentInternalLevelTwoScheduleEntity, Long> {

    Optional<RecruitmentInternalLevelTwoScheduleEntity> findByRecruitmentInterviewDetailRecruitmentInterviewDetailId(
            Long recruitmentInterviewDetailId);

    List<RecruitmentInternalLevelTwoScheduleEntity> findByRecruitmentInterviewDetailRecruitmentInterviewDetailIdIn(
            List<Long> recruitmentInterviewDetailIds);

    @Query("select distinct schedule from RecruitmentInternalLevelTwoScheduleEntity schedule "
            + "join fetch schedule.recruitmentInterviewDetail candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch schedule.panelMembers panelMember "
            + "where notification.internalVacancyOpening.internalVacancyOpeningId = :internalVacancyOpeningId")
    List<RecruitmentInternalLevelTwoScheduleEntity> findByInternalVacancyOpeningIdWithPanelMembers(
            @Param("internalVacancyOpeningId") Long internalVacancyOpeningId);

    @Query(
            value = "select schedule from RecruitmentInternalLevelTwoScheduleEntity schedule "
                    + "join fetch schedule.recruitmentInterviewDetail candidate "
                    + "join fetch candidate.recruitmentNotification notification "
                    + "left join fetch notification.projectMst project left join fetch notification.cell cell "
                    + "left join fetch candidate.designationVacancy vacancy "
                    + "left join fetch vacancy.designationMst designation "
                    + "where notification.internalVacancyOpening is not null "
                    + "and candidate.active = true "
                    + "and schedule.interviewDateTime is not null "
                    + "and not exists (select 1 from AgencyCandidatePreOnboardingEntity preOnboarding "
                    + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null) "
                    + "and (:searchPattern is null "
                    + "or upper(notification.requestId) like :searchPattern "
                    + "or upper(coalesce(cell.cellName, project.projectName)) like :searchPattern "
                    + "or upper(coalesce(candidate.candidateName, '')) like :searchPattern)",
            countQuery = "select count(schedule) from RecruitmentInternalLevelTwoScheduleEntity schedule "
                    + "join schedule.recruitmentInterviewDetail candidate "
                    + "join candidate.recruitmentNotification notification "
                    + "left join notification.projectMst project left join notification.cell cell "
                    + "where notification.internalVacancyOpening is not null "
                    + "and candidate.active = true "
                    + "and schedule.interviewDateTime is not null "
                    + "and not exists (select 1 from AgencyCandidatePreOnboardingEntity preOnboarding "
                    + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null) "
                    + "and (:searchPattern is null "
                    + "or upper(notification.requestId) like :searchPattern "
                    + "or upper(coalesce(cell.cellName, project.projectName)) like :searchPattern "
                    + "or upper(coalesce(candidate.candidateName, '')) like :searchPattern)")
    Page<RecruitmentInternalLevelTwoScheduleEntity> findHrScheduledCandidatePage(
            @Param("searchPattern") String searchPattern,
            Pageable pageable);

    @Query(
            value = "select distinct schedule from RecruitmentInternalLevelTwoScheduleEntity schedule "
                    + "join fetch schedule.recruitmentInterviewDetail candidate "
                    + "join fetch candidate.recruitmentNotification notification "
                    + "left join fetch notification.projectMst project left join fetch notification.cell cell "
                    + "left join fetch candidate.designationVacancy vacancy "
                    + "left join fetch vacancy.designationMst designation "
                    + "join schedule.panelMembers panelMember "
                    + "where notification.internalVacancyOpening is not null "
                    + "and candidate.active = true "
                    + "and panelMember.panelUserId = :panelUserId "
                    + "and candidate.finalDecisionStatus is null "
                    + "and (:searchPattern is null "
                    + "or upper(notification.requestId) like :searchPattern "
                    + "or upper(coalesce(cell.cellName, project.projectName)) like :searchPattern "
                    + "or upper(coalesce(candidate.candidateName, '')) like :searchPattern)",
            countQuery = "select count(distinct schedule) from RecruitmentInternalLevelTwoScheduleEntity schedule "
                    + "join schedule.recruitmentInterviewDetail candidate "
                    + "join candidate.recruitmentNotification notification "
                    + "left join notification.projectMst project left join notification.cell cell "
                    + "join schedule.panelMembers panelMember "
                    + "where notification.internalVacancyOpening is not null "
                    + "and candidate.active = true "
                    + "and panelMember.panelUserId = :panelUserId "
                    + "and candidate.finalDecisionStatus is null "
                    + "and (:searchPattern is null "
                    + "or upper(notification.requestId) like :searchPattern "
                    + "or upper(coalesce(cell.cellName, project.projectName)) like :searchPattern "
                    + "or upper(coalesce(candidate.candidateName, '')) like :searchPattern)")
    Page<RecruitmentInternalLevelTwoScheduleEntity> findAssignedCandidatePageForPanelUser(
            @Param("panelUserId") Long panelUserId,
            @Param("searchPattern") String searchPattern,
            Pageable pageable);

    @Query("select distinct schedule from RecruitmentInternalLevelTwoScheduleEntity schedule "
            + "join fetch schedule.recruitmentInterviewDetail candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project left join fetch notification.cell cell "
            + "left join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "left join fetch schedule.panelMembers panelMember "
            + "where candidate.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and candidate.active = true "
            + "and notification.internalVacancyOpening is not null")
    Optional<RecruitmentInternalLevelTwoScheduleEntity> findDetailedInternalScheduleByCandidateId(
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId);

    @Query("select distinct schedule from RecruitmentInternalLevelTwoScheduleEntity schedule "
            + "join fetch schedule.recruitmentInterviewDetail candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project left join fetch notification.cell cell "
            + "left join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "left join fetch schedule.panelMembers panelMember "
            + "where candidate.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and candidate.active = true "
            + "and notification.internalVacancyOpening is not null "
            + "and exists (select 1 from RecruitmentInternalLevelTwoPanelMemberEntity member "
            + "where member.schedule = schedule and member.panelUserId = :panelUserId)")
    Optional<RecruitmentInternalLevelTwoScheduleEntity> findDetailedInternalScheduleByCandidateIdAndPanelUserId(
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId,
            @Param("panelUserId") Long panelUserId);
}
