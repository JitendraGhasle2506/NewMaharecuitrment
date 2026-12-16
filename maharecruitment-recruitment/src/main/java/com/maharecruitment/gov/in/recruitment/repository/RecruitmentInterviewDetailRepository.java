package com.maharecruitment.gov.in.recruitment.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.recruitment.entity.RecruitmentInterviewDetailEntity;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyShortlistedCandidateProjectSummaryProjection;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencySelectedCandidateProjectSummaryProjection;
import com.maharecruitment.gov.in.recruitment.repository.projection.DepartmentNotificationCandidateSummaryProjection;
import com.maharecruitment.gov.in.recruitment.repository.projection.InternalVacancyCandidateRequestSummaryMetricsProjection;
import com.maharecruitment.gov.in.recruitment.repository.projection.InternalVacancyCandidateRequestSummaryProjection;

import jakarta.persistence.LockModeType;

@Repository
public interface RecruitmentInterviewDetailRepository extends JpaRepository<RecruitmentInterviewDetailEntity, Long> {

    interface AgencyReportAvailability {
        Long getCandidateId();
        boolean getLevelTwoAvailable();
    }

    @Query("""
            select c.recruitmentInterviewDetailId as candidateId,
                   case when c.finalDecisionStatus in ('SELECTED', 'REJECTED') and count(f) > 0
                        then true else false end as levelTwoAvailable
            from RecruitmentInterviewDetailEntity c
            join c.recruitmentNotification n join n.internalVacancyOpening opening
            left join RecruitmentInternalLevelTwoScheduleEntity s on s.recruitmentInterviewDetail = c
            left join RecruitmentInternalLevelTwoFeedbackEntity f on f.schedule = s and f.submittedAt is not null
            where c.agency.agencyId = :agencyId and c.active = true and c.assessmentSubmitted = true
              and c.recruitmentInterviewDetailId in :ids and n.status <> CLOSED and opening.status = OPEN
              and not exists (select 1 from AgencyCandidatePreOnboardingEntity pre
                              where pre.interviewDetail = c and pre.onboardedAt is not null)
            group by c.recruitmentInterviewDetailId, c.finalDecisionStatus
            """)
    List<AgencyReportAvailability> findAgencyReports(@Param("agencyId") Long agencyId, @Param("ids") List<Long> ids);

    interface LevelTwoShortlistEntry {
        Long getCandidateId();
        Long getVacancyId();
        LocalDateTime getInterviewDateTime();
    }

    @Query("""
            select c.recruitmentInterviewDetailId as candidateId,
                   c.designationVacancy.recruitmentDesignationVacancyId as vacancyId,
                   schedule.interviewDateTime as interviewDateTime
            from RecruitmentInterviewDetailEntity c
            join c.recruitmentNotification n join n.internalVacancyOpening opening
            left join RecruitmentInternalLevelTwoScheduleEntity schedule on schedule.recruitmentInterviewDetail = c
            where c.agency.agencyId = :agencyId and c.active = true and c.assessmentSubmitted = true
              and c.finalDecisionStatus is null and n.status <> CLOSED and opening.status = OPEN
              and c.candidateStatus in (SHORTLISTED_BY_DEPARTMENT, INTERVIEW_SCHEDULED_BY_AGENCY)
              and not exists (select 1 from AgencyCandidatePreOnboardingEntity pre
                              where pre.interviewDetail = c and pre.onboardedAt is not null)
              and c.recruitmentInterviewDetailId in (
                  select a.interviewDetail.recruitmentInterviewDetailId from InternalVacancyPanelAssessmentEntity a
                  left join a.assessorEmployee employee
                  where a.status = 'SUBMITTED' and a.interviewDetail.agency.agencyId = :agencyId
                  group by a.interviewDetail.recruitmentInterviewDetailId
                  having count(distinct coalesce(a.assessorUser.id, employee.user.id, -employee.employeeId)) >= 2
                     and count(a.totalScore) = count(a) and min(a.totalScore) > 12)
            """)
    List<LevelTwoShortlistEntry> findQualifiedForLevelTwo(@Param("agencyId") Long agencyId);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "where candidate.createdDateTime > :appliedAfter "
            + "and (lower(candidate.candidateEmail) in :candidateEmails "
            + "or candidate.candidateMobile in :candidateMobiles) "
            + "order by candidate.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findRecentApplications(
            @Param("candidateEmails") Collection<String> candidateEmails,
            @Param("candidateMobiles") Collection<String> candidateMobiles,
            @Param("appliedAfter") LocalDateTime appliedAfter);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.recruitmentNotification.recruitmentNotificationId = :recruitmentNotificationId "
            + "and candidate.agency.agencyId = :agencyId "
            + "and candidate.active = true "
            + "order by candidate.recruitmentInterviewDetailId desc")
    List<RecruitmentInterviewDetailEntity> findActiveCandidatesByNotificationAndAgency(
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("agencyId") Long agencyId);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and candidate.active = true "
            + "and candidate.candidateStatus in ("
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT, "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY"
            + ") "
            + "and candidate.finalDecisionStatus is null "
            + "order by candidate.departmentShortlistedAt desc, candidate.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findAllShortlistedCandidatesByAgency(@Param("agencyId") Long agencyId);

    @Query("""
            select n.recruitmentNotificationId as recruitmentNotificationId, n.requestId as requestId,
                   coalesce(cell.cellName, p.projectName) as projectName, p.projectId as projectId, cell.cellId as cellId,
                   v.recruitmentDesignationVacancyId as vacancyId, d.designationName as designationName,
                   coalesce(nullif(trim(l.levelName), ''), v.levelCode) as levelName, v.numberOfVacancy as vacancies,
                   t.notifiedAt as notifiedAt, cast(n.status as string) as notificationStatus,
                   count(c) as submittedCount,
                sum(case when c.finalDecisionStatus = 'SELECTED' then 1 else 0 end) as selectedCount,
                   sum(case when c.finalDecisionStatus = 'REJECTED' or
                       (c.finalDecisionStatus is null and c.candidateStatus = REJECTED_BY_DEPARTMENT)
                       then 1 else 0 end) as rejectedCount,
                   sum(case when c.finalDecisionStatus is null and c.candidateStatus <> REJECTED_BY_DEPARTMENT
                       then 1 else 0 end) as inProcessCount,
                   sum(case when c.finalDecisionStatus is null and c.candidateStatus = SHORTLISTED_BY_DEPARTMENT
                       and c.recruitmentInterviewDetailId not in :levelTwoIds
                       then 1 else 0 end) as shortlistedCandidatesCount,
                   sum(case when c.finalDecisionStatus is null and c.candidateStatus = INTERVIEW_SCHEDULED_BY_AGENCY
                       and c.recruitmentInterviewDetailId not in :levelTwoIds
                       then 1 else 0 end) as scheduledCount,
                   max(c.departmentShortlistedAt) as latestShortlistedAt
            from RecruitmentInterviewDetailEntity c join c.recruitmentNotification n
            join c.designationVacancy v left join v.designationMst d
            left join d.levels l on upper(l.levelCode) = upper(v.levelCode)
            left join n.projectMst p left join n.cell cell
            left join AgencyNotificationTrackingEntity t on t.recruitmentNotification = n and t.agency = c.agency
            where c.agency.agencyId = :agencyId and c.active = true
              and not exists (select 1 from AgencyCandidatePreOnboardingEntity pre
                              where pre.interviewDetail = c and pre.onboardedAt is not null)
              and not exists (select 1 from EmployeeEntity e where e.preOnboarding.interviewDetail = c
                              and upper(e.status) = 'RESIGNED')
            group by n.recruitmentNotificationId, n.requestId, p.projectId, cell.cellId, p.projectName, cell.cellName,
                     v.recruitmentDesignationVacancyId, d.designationName, l.levelName, v.levelCode, v.numberOfVacancy,
                     t.notifiedAt, n.status
            order by max(c.departmentShortlistedAt) desc, v.recruitmentDesignationVacancyId
            """)
    List<AgencyShortlistedCandidateProjectSummaryProjection> findShortlistedCandidateProjectSummariesByAgency(
            @Param("agencyId") Long agencyId, @Param("levelTwoIds") List<Long> levelTwoIds);

    String AGENCY_CANDIDATE_FILTER = """
            where candidate.agency.agencyId = :agencyId and candidate.active = true
              and candidate.recruitmentNotification.recruitmentNotificationId in :notificationIds
              and (:vacancyId is null or vacancy.recruitmentDesignationVacancyId = :vacancyId)
              and not exists (select 1 from AgencyCandidatePreOnboardingEntity pre
                              where pre.interviewDetail = candidate and pre.onboardedAt is not null)
              and not exists (select 1 from EmployeeEntity e where e.preOnboarding.interviewDetail = candidate
                              and upper(e.status) = 'RESIGNED')
              and (:stage = 'ALL'
                or (:stage = 'SELECTED' and candidate.finalDecisionStatus = 'SELECTED')
                or (:stage = 'REJECTED' and candidate.finalDecisionStatus = 'REJECTED')
                or (candidate.finalDecisionStatus is null and (
                    (:stage = 'REJECTED' and candidate.candidateStatus = REJECTED_BY_DEPARTMENT)
                    or (:stage = 'IN_PROCESS' and candidate.candidateStatus <> REJECTED_BY_DEPARTMENT)
                    or (:stage = 'L2' and candidate.recruitmentInterviewDetailId in :levelTwoIds)
                    or (candidate.recruitmentInterviewDetailId not in :levelTwoIds and (
                        (:stage = 'SHORTLISTED' and candidate.candidateStatus = SHORTLISTED_BY_DEPARTMENT)
                        or (:stage = 'SCHEDULED' and candidate.candidateStatus = INTERVIEW_SCHEDULED_BY_AGENCY))))))
              and (:searchPattern is null or upper(candidate.candidateName) like :searchPattern
                or upper(candidate.candidateEmail) like :searchPattern
                or upper(designation.designationName) like :searchPattern)
            """;

    @Query(value = "select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + AGENCY_CANDIDATE_FILTER
            + "order by candidate.departmentShortlistedAt desc, candidate.createdDateTime desc",
            countQuery = "select count(candidate.recruitmentInterviewDetailId) "
                    + "from RecruitmentInterviewDetailEntity candidate "
                    + "left join candidate.designationVacancy vacancy "
                    + "left join vacancy.designationMst designation "
            + AGENCY_CANDIDATE_FILTER)
    Page<RecruitmentInterviewDetailEntity> findShortlistedCandidatesByAgency(
            @Param("agencyId") Long agencyId,
            @Param("notificationIds") List<Long> notificationIds,
            @Param("vacancyId") Long vacancyId,
            @Param("stage") String stage,
            @Param("levelTwoIds") List<Long> levelTwoIds,
            @Param("searchPattern") String searchPattern,
            Pageable pageable);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and candidate.active = true "
            + "and candidate.finalDecisionStatus = 'SELECTED' "
            + "and not exists (select preOnboarding.preOnboardingId "
            + "from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null) "
            + "order by candidate.finalDecisionAt desc, candidate.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findSelectedCandidatesByAgency(@Param("agencyId") Long agencyId);

    @Query(value = "select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and candidate.recruitmentNotification.recruitmentNotificationId = :recruitmentNotificationId "
            + "and candidate.active = true "
            + "and candidate.finalDecisionStatus = 'SELECTED' "
            + "and (:searchPattern is null or upper(candidate.candidateName) like :searchPattern "
            + "or upper(candidate.candidateEmail) like :searchPattern "
            + "or upper(designation.designationName) like :searchPattern) "
            + "and not exists (select preOnboarding.preOnboardingId "
            + "from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null) "
            + "order by candidate.finalDecisionAt desc, candidate.createdDateTime desc",
            countQuery = "select count(candidate.recruitmentInterviewDetailId) "
                    + "from RecruitmentInterviewDetailEntity candidate "
                    + "left join candidate.designationVacancy vacancy "
                    + "left join vacancy.designationMst designation "
                    + "where candidate.agency.agencyId = :agencyId "
                    + "and candidate.recruitmentNotification.recruitmentNotificationId = :recruitmentNotificationId "
                    + "and candidate.active = true "
                    + "and candidate.finalDecisionStatus = 'SELECTED' "
                    + "and (:searchPattern is null or upper(candidate.candidateName) like :searchPattern "
                    + "or upper(candidate.candidateEmail) like :searchPattern "
                    + "or upper(designation.designationName) like :searchPattern) "
                    + "and not exists (select preOnboarding.preOnboardingId "
                    + "from AgencyCandidatePreOnboardingEntity preOnboarding "
                    + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null)")
    Page<RecruitmentInterviewDetailEntity> findSelectedCandidatesByAgencyAndNotification(
            @Param("agencyId") Long agencyId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("searchPattern") String searchPattern,
            Pageable pageable);

    @Query("select n.recruitmentNotificationId as recruitmentNotificationId, "
            + "n.requestId as requestId, "
            + "coalesce(cell.cellName, p.projectName) as projectName, "
            + "count(c.recruitmentInterviewDetailId) as selectedCandidatesCount, "
            + "max(c.finalDecisionAt) as latestDecisionAt "
            + "from RecruitmentInterviewDetailEntity c "
            + "join c.recruitmentNotification n "
            + "left join n.projectMst p left join n.cell cell "
            + "where c.agency.agencyId = :agencyId "
            + "and c.active = true "
            + "and c.finalDecisionStatus = 'SELECTED' "
            + "and not exists (select preOnboarding.preOnboardingId "
            + "from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = c and preOnboarding.onboardedAt is not null) "
            + "group by n.recruitmentNotificationId, n.requestId, p.projectName, cell.cellName "
            + "order by max(c.finalDecisionAt) desc")
    List<AgencySelectedCandidateProjectSummaryProjection> findSelectedCandidateProjectSummariesByAgency(
            @Param("agencyId") Long agencyId);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch notification.internalVacancyOpening opening "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and candidate.active = true "
            + "and candidate.assessmentSubmitted = true "
            + "and notification.internalVacancyOpening is not null "
            + "and notification.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and not exists (select 1 from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null) "
            + "order by coalesce(candidate.assessmentSubmittedAt, candidate.createdDateTime) desc, "
            + "candidate.recruitmentInterviewDetailId desc")
    List<RecruitmentInterviewDetailEntity> findInternalAssessmentSubmittedCandidatesByAgency(
            @Param("agencyId") Long agencyId);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch notification.internalVacancyOpening opening "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and notification.recruitmentNotificationId = :recruitmentNotificationId "
            + "and candidate.active = true "
            + "and candidate.assessmentSubmitted = true "
            + "and notification.internalVacancyOpening is not null "
            + "and notification.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and not exists (select 1 from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null) "
            + "order by coalesce(candidate.assessmentSubmittedAt, candidate.createdDateTime) desc, "
            + "candidate.recruitmentInterviewDetailId desc")
    List<RecruitmentInterviewDetailEntity> findInternalAssessmentSubmittedCandidatesByAgencyAndNotification(
            @Param("agencyId") Long agencyId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch notification.internalVacancyOpening opening "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and notification.recruitmentNotificationId = :recruitmentNotificationId "
            + "and candidate.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and candidate.active = true "
            + "and candidate.assessmentSubmitted = true "
            + "and notification.internalVacancyOpening is not null "
            + "and notification.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and not exists (select 1 from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null)")
    Optional<RecruitmentInterviewDetailEntity> findInternalAssessmentSubmittedCandidateByAgencyAndNotificationAndId(
            @Param("agencyId") Long agencyId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch notification.internalVacancyOpening opening "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.agency.agencyId = :agencyId "
            + "and notification.recruitmentNotificationId = :recruitmentNotificationId "
            + "and candidate.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and candidate.active = true "
            + "and candidate.assessmentSubmitted = true "
            + "and notification.internalVacancyOpening is not null "
            + "and notification.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and not exists (select 1 from AgencyCandidatePreOnboardingEntity preOnboarding "
            + "where preOnboarding.interviewDetail = candidate and preOnboarding.onboardedAt is not null)")
    Optional<RecruitmentInterviewDetailEntity> findInternalAssessmentSubmittedCandidateByAgencyAndNotificationAndIdForUpdate(
            @Param("agencyId") Long agencyId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId);

    @Query("select n.recruitmentNotificationId as recruitmentNotificationId, "
            + "n.requestId as requestId, "
            + "n.departmentProjectApplicationId as departmentProjectApplicationId, "
            + "coalesce(cell.cellName, p.projectName) as projectName, "
            + "count(c.recruitmentInterviewDetailId) as totalCandidates, "
            + "coalesce(sum(case when c.departmentShortlistedAt is null then 1 else 0 end), 0) as pendingCandidates, "
            + "coalesce(sum(case when c.departmentShortlistedAt is not null and c.candidateStatus <> "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT "
            + "and (c.finalDecisionStatus is null or c.finalDecisionStatus <> 'SELECTED') "
            + "then 1 else 0 end), 0) as shortlistedCandidates, "
            + "coalesce(sum(case when c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT "
            + "then 1 else 0 end), 0) as rejectedCandidates, "
            + "coalesce(sum(case when c.assessmentSubmitted = true and c.finalDecisionStatus is null then 1 else 0 end), 0) "
            + "as assessmentPendingFinalDecisionCandidates, "
            + "coalesce(sum(case when c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
            + "and c.departmentShortlistedAt is not null "
            + "and c.interviewDateTime is not null "
            + "and c.finalDecisionStatus is null then 1 else 0 end), 0) "
            + "as availableForInterviewScheduleCandidates, "
            + "coalesce(sum(case when c.finalDecisionStatus = 'SELECTED' then 1 else 0 end), 0) "
            + "as selectedCandidates, "
            + "max(c.createdDateTime) as latestSubmittedAt "
            + "from RecruitmentInterviewDetailEntity c "
            + "join c.recruitmentNotification n "
            + "left join n.projectMst p left join n.cell cell "
            + "where n.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true "
            + "group by n.recruitmentNotificationId, n.requestId, n.departmentProjectApplicationId, p.projectName, cell.cellName "
            + "order by max(c.createdDateTime) desc")
    List<DepartmentNotificationCandidateSummaryProjection> findDepartmentCandidateSummaries(
            @Param("departmentRegistrationId") Long departmentRegistrationId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where n.recruitmentNotificationId = :recruitmentNotificationId "
            + "and n.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true "
            + "order by c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findCandidatesForDepartmentReview(
            @Param("departmentRegistrationId") Long departmentRegistrationId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where upper(n.requestId) = upper(:requestId) "
            + "and n.internalVacancyOpening is not null "
            + "and c.active = true "
            + "order by case when c.interviewDateTime is null then 1 else 0 end asc, "
            + "c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findActiveCandidatesForInternalVacancyByRequestId(
            @Param("requestId") String requestId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join n.internalVacancyOpening opening "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where (upper(opening.createdByEmail) = upper(:actorEmail) "
            + "   or exists (select 1 from opening.interviewAuthorities auth where auth.user.id = :userId) "
            + "   or exists (select 1 from opening.interviewEmployees emp where emp.employee.employeeId = :employeeId)) "
            + "and n.internalVacancyOpening is not null "
            + "and n.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and c.active = true "
            + "order by upper(n.requestId) asc, "
            + "case when c.interviewDateTime is null then 1 else 0 end asc, "
            + "c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findActiveCandidatesForInternalVacanciesAccessibleToActor(
            @Param("actorEmail") String actorEmail,
            @Param("userId") Long userId,
            @Param("employeeId") Long employeeId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join n.internalVacancyOpening opening "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where upper(n.requestId) = upper(:requestId) "
            + "and (upper(opening.createdByEmail) = upper(:actorEmail) "
            + "   or exists (select 1 from opening.interviewAuthorities auth where auth.user.id = :userId) "
            + "   or exists (select 1 from opening.interviewEmployees emp where emp.employee.employeeId = :employeeId)) "
            + "and n.internalVacancyOpening is not null "
            + "and n.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and c.active = true "
            + "order by case when c.interviewDateTime is null then 1 else 0 end asc, "
            + "c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findActiveCandidatesForInternalVacancyAccessibleToActor(
            @Param("requestId") String requestId,
            @Param("actorEmail") String actorEmail,
            @Param("userId") Long userId,
            @Param("employeeId") Long employeeId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where n.internalVacancyOpening is not null "
            + "and c.active = true "
            + "order by upper(n.requestId) asc, "
            + "case when c.interviewDateTime is null then 1 else 0 end asc, "
            + "c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findActiveCandidatesForInternalVacancies();

    @Query(
            value = "select upper(n.requestId) as requestId, "
                    + "coalesce(cell.cellName, p.projectName) as projectName, "
                    + "count(c.recruitmentInterviewDetailId) as totalCandidates, "
                    + "coalesce(sum(case when c.candidateStatus is null then 1 else 0 end), 0) as pendingReviewCandidates, "
                    + "coalesce(sum(case when c.candidateStatus = "
                    + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT "
                    + "then 1 else 0 end), 0) as shortlistedCandidates, "
                    + "coalesce(sum(case when c.candidateStatus = "
                    + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT "
                    + "then 1 else 0 end), 0) as rejectedCandidates, "
                    + "coalesce(sum(case when c.candidateStatus = "
                    + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
                    + "and (c.assessmentSubmitted is null or c.assessmentSubmitted = false) then 1 else 0 end), 0) "
                    + "as interviewScheduledCandidates, "
                    + "coalesce(sum(case when c.assessmentSubmitted = true then 1 else 0 end), 0) "
                    + "as feedbackSubmittedCandidates, "
                    + "max(c.createdDateTime) as latestSubmittedAt "
                    + "from RecruitmentInterviewDetailEntity c "
                    + "join c.recruitmentNotification n "
                    + "left join n.projectMst p left join n.cell cell "
                    + "where n.internalVacancyOpening is not null "
                    + "and c.active = true "
                    + "and (:searchPattern is null "
                    + "or upper(n.requestId) like :searchPattern "
                    + "or upper(coalesce(cell.cellName, p.projectName)) like :searchPattern) "
                    + "group by n.recruitmentNotificationId, n.requestId, p.projectName, cell.cellName "
                    + "order by max(c.createdDateTime) desc",
            countQuery = "select count(distinct n.recruitmentNotificationId) "
                    + "from RecruitmentInterviewDetailEntity c "
                    + "join c.recruitmentNotification n "
                    + "left join n.projectMst p left join n.cell cell "
                    + "where n.internalVacancyOpening is not null "
                    + "and c.active = true "
                    + "and (:searchPattern is null "
                    + "or upper(n.requestId) like :searchPattern "
                    + "or upper(coalesce(cell.cellName, p.projectName)) like :searchPattern)")
    Page<InternalVacancyCandidateRequestSummaryProjection> findInternalVacancyCandidateRequestSummaryPage(
            @Param("searchPattern") String searchPattern,
            Pageable pageable);

    @Query("select count(distinct n.recruitmentNotificationId) as requestCount, "
            + "count(c.recruitmentInterviewDetailId) as totalCandidates, "
            + "coalesce(sum(case when c.candidateStatus is null then 1 else 0 end), 0) as pendingReviewCandidates, "
            + "coalesce(sum(case when c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.SHORTLISTED_BY_DEPARTMENT "
            + "then 1 else 0 end), 0) as shortlistedCandidates, "
            + "coalesce(sum(case when c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.REJECTED_BY_DEPARTMENT "
            + "then 1 else 0 end), 0) as rejectedCandidates, "
            + "coalesce(sum(case when c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
            + "and (c.assessmentSubmitted is null or c.assessmentSubmitted = false) then 1 else 0 end), 0) "
            + "as interviewScheduledCandidates, "
            + "coalesce(sum(case when c.assessmentSubmitted = true then 1 else 0 end), 0) "
            + "as feedbackSubmittedCandidates "
            + "from RecruitmentInterviewDetailEntity c "
            + "join c.recruitmentNotification n "
            + "left join n.projectMst p left join n.cell cell "
            + "where n.internalVacancyOpening is not null "
            + "and c.active = true "
            + "and (:searchPattern is null "
            + "or upper(n.requestId) like :searchPattern "
            + "or upper(coalesce(cell.cellName, p.projectName)) like :searchPattern)")
    InternalVacancyCandidateRequestSummaryMetricsProjection summarizeInternalVacancyCandidateRequestMetrics(
            @Param("searchPattern") String searchPattern);

    boolean existsByRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyIdAndActiveTrueAndCandidateEmailIgnoreCase(
            Long recruitmentNotificationId,
            Long agencyId,
            String candidateEmail);

    long countByAgencyAgencyIdAndInterviewDateTimeIsNotNull(Long agencyId);

    boolean existsByRecruitmentNotificationRecruitmentNotificationIdAndActiveTrue(Long recruitmentNotificationId);

    boolean existsByRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyIdAndActiveTrueAndCandidateMobile(
            Long recruitmentNotificationId,
            Long agencyId,
            String candidateMobile);

    Optional<RecruitmentInterviewDetailEntity>
            findByRecruitmentInterviewDetailIdAndRecruitmentNotificationRecruitmentNotificationIdAndAgencyAgencyId(
                    Long recruitmentInterviewDetailId,
                    Long recruitmentNotificationId,
                    Long agencyId);

    @Query("select candidate "
            + "from RecruitmentInterviewDetailEntity candidate "
            + "join fetch candidate.recruitmentNotification notification "
            + "left join fetch notification.projectMst project "
            + "join fetch candidate.agency agency "
            + "join fetch candidate.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where candidate.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and candidate.agency.agencyId = :agencyId "
            + "and candidate.active = true "
            + "and candidate.finalDecisionStatus = 'SELECTED'")
    Optional<RecruitmentInterviewDetailEntity> findSelectedCandidateByIdAndAgency(
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId,
            @Param("agencyId") Long agencyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "where c.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and c.recruitmentNotification.recruitmentNotificationId = :recruitmentNotificationId "
            + "and c.recruitmentNotification.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true")
    Optional<RecruitmentInterviewDetailEntity> findByIdForDepartmentReviewUpdate(
            @Param("departmentRegistrationId") Long departmentRegistrationId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join c.recruitmentNotification n "
            + "join n.internalVacancyOpening opening "
            + "where upper(n.requestId) = upper(:requestId) "
            + "and c.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and upper(opening.createdByEmail) = upper(:actorEmail) "
            + "and n.internalVacancyOpening is not null "
            + "and n.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and c.active = true")
    Optional<RecruitmentInterviewDetailEntity> findByIdForInternalVacancyRequesterReviewUpdate(
            @Param("requestId") String requestId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId,
            @Param("actorEmail") String actorEmail);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "join n.internalVacancyOpening opening "
            + "where upper(n.requestId) = upper(:requestId) "
            + "and c.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and (exists (select 1 from opening.interviewAuthorities auth where auth.user.id = :userId) "
            + "   or exists (select 1 from opening.interviewEmployees emp where emp.employee.employeeId = :employeeId)) "
            + "and n.internalVacancyOpening is not null "
            + "and n.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and c.active = true")
    Optional<RecruitmentInterviewDetailEntity> findByIdForInternalVacancyInterviewWorkflowUpdate(
            @Param("requestId") String requestId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId,
            @Param("userId") Long userId,
            @Param("employeeId") Long employeeId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "join fetch c.agency agency "
            + "join n.internalVacancyOpening opening "
            + "where upper(n.requestId) = upper(:requestId) "
            + "and c.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and (exists (select 1 from opening.interviewAuthorities auth where auth.user.id = :userId) "
            + "   or exists (select 1 from opening.interviewEmployees emp where emp.employee.employeeId = :employeeId)) "
            + "and n.internalVacancyOpening is not null "
            + "and n.status <> com.maharecruitment.gov.in.recruitment.entity.RecruitmentNotificationStatus.CLOSED "
            + "and opening.status = com.maharecruitment.gov.in.recruitment.entity.InternalVacancyOpeningStatus.OPEN "
            + "and c.active = true")
    Optional<RecruitmentInterviewDetailEntity> findByIdForInternalVacancyInterviewWorkflowView(
            @Param("requestId") String requestId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId,
            @Param("userId") Long userId,
            @Param("employeeId") Long employeeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where c.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and n.recruitmentNotificationId = :recruitmentNotificationId "
            + "and n.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true")
    Optional<RecruitmentInterviewDetailEntity> findByIdForDepartmentInterviewWorkflowUpdate(
            @Param("departmentRegistrationId") Long departmentRegistrationId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "join fetch c.agency agency "
            + "where c.recruitmentInterviewDetailId = :recruitmentInterviewDetailId "
            + "and n.recruitmentNotificationId = :recruitmentNotificationId "
            + "and n.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true")
    Optional<RecruitmentInterviewDetailEntity> findByIdForDepartmentInterviewWorkflowView(
            @Param("departmentRegistrationId") Long departmentRegistrationId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId,
            @Param("recruitmentInterviewDetailId") Long recruitmentInterviewDetailId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where n.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true "
            + "and c.finalDecisionStatus = 'SELECTED' "
            + "order by c.finalDecisionAt desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findSelectedCandidatesForDepartment(
            @Param("departmentRegistrationId") Long departmentRegistrationId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where n.departmentRegistrationId = :departmentRegistrationId "
            + "and n.recruitmentNotificationId = :recruitmentNotificationId "
            + "and c.active = true "
            + "and c.finalDecisionStatus = 'SELECTED' "
            + "order by c.finalDecisionAt desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findSelectedCandidatesForDepartmentByNotification(
            @Param("departmentRegistrationId") Long departmentRegistrationId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where n.departmentRegistrationId = :departmentRegistrationId "
            + "and c.active = true "
            + "and c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
            + "and c.departmentShortlistedAt is not null "
            + "and c.interviewDateTime is not null "
            + "and c.finalDecisionStatus is null "
            + "order by c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findInterviewScheduleAvailableCandidatesForDepartment(
            @Param("departmentRegistrationId") Long departmentRegistrationId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where n.departmentRegistrationId = :departmentRegistrationId "
            + "and n.recruitmentNotificationId = :recruitmentNotificationId "
            + "and c.active = true "
            + "and c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
            + "and c.departmentShortlistedAt is not null "
            + "and c.interviewDateTime is not null "
            + "and c.finalDecisionStatus is null "
            + "order by c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findInterviewScheduleAvailableCandidatesForDepartmentByNotification(
            @Param("departmentRegistrationId") Long departmentRegistrationId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId);

    @Query("select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where c.active = true "
            + "and c.interviewAuthority = 'MAHAIT_HR' "
            + "and c.candidateStatus = "
            + "com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
            + "and c.departmentShortlistedAt is not null "
            + "and c.interviewDateTime is not null "
            + "and c.finalDecisionStatus is null "
            + "order by c.interviewDateTime desc, c.createdDateTime desc")
    List<RecruitmentInterviewDetailEntity> findExternalInterviewsForHR();

    @Query(value = "select c "
            + "from RecruitmentInterviewDetailEntity c "
            + "join fetch c.recruitmentNotification n "
            + "left join fetch n.projectMst p left join fetch n.cell cell "
            + "inner join RecruitmentExternalInterviewPanelMemberEntity panel on panel.recruitmentInterviewDetail.recruitmentInterviewDetailId = c.recruitmentInterviewDetailId "
            + "join fetch c.agency agency "
            + "join fetch c.designationVacancy vacancy "
            + "left join fetch vacancy.designationMst designation "
            + "where panel.panelUserId = :userId "
            + "and c.active = true "
            + "and c.candidateStatus = com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
            + "and (:search is null or upper(n.requestId) like :search or upper(coalesce(cell.cellName, p.projectName)) like :search or upper(c.candidateName) like :search) "
            + "order by case when c.interviewDateTime is null then 1 else 0 end asc, "
            + "c.interviewDateTime desc, c.createdDateTime desc",
            countQuery = "select count(c.recruitmentInterviewDetailId) "
                    + "from RecruitmentInterviewDetailEntity c "
                    + "join c.recruitmentNotification n "
                    + "left join n.projectMst p left join n.cell cell "
                    + "inner join RecruitmentExternalInterviewPanelMemberEntity panel on panel.recruitmentInterviewDetail.recruitmentInterviewDetailId = c.recruitmentInterviewDetailId "
                    + "where panel.panelUserId = :userId "
                    + "and c.active = true "
                    + "and c.candidateStatus = com.maharecruitment.gov.in.recruitment.entity.RecruitmentCandidateStatus.INTERVIEW_SCHEDULED_BY_AGENCY "
                    + "and (:search is null or upper(n.requestId) like :search or upper(coalesce(cell.cellName, p.projectName)) like :search or upper(c.candidateName) like :search)")
    Page<RecruitmentInterviewDetailEntity> findAssignedExternalCandidatesForPanelUser(
            @Param("userId") Long userId,
            @Param("search") String search,
            Pageable pageable);

}
