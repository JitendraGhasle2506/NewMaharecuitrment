package com.maharecruitment.gov.in.recruitment.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.recruitment.entity.RecruitmentDesignationVacancyEntity;
import com.maharecruitment.gov.in.recruitment.repository.projection.AgencyVacancySummary;

import jakarta.persistence.LockModeType;

@Repository
public interface RecruitmentDesignationVacancyRepository
        extends JpaRepository<RecruitmentDesignationVacancyEntity, Long> {

    Optional<RecruitmentDesignationVacancyEntity>
            findByRecruitmentDesignationVacancyIdAndNotificationRecruitmentNotificationId(
                    Long recruitmentDesignationVacancyId,
                    Long recruitmentNotificationId);

    @Query("""
            select v.notification.recruitmentNotificationId as notificationId,
                   d.designationName as designationName,
                   coalesce(nullif(trim(l.levelName), ''), v.levelCode) as levelName,
                   v.numberOfVacancy as numberOfVacancy,
                   count(c) as submittedApplicantCount,
                   sum(case when c.finalDecisionStatus = 'REJECTED'
                              or (c.finalDecisionStatus is null and c.candidateStatus = REJECTED_BY_DEPARTMENT)
                            then 1 else 0 end) as rejectedCount,
                   sum(case when c.finalDecisionStatus is null and c.candidateStatus <> REJECTED_BY_DEPARTMENT
                            then 1 else 0 end) as inProcessCount
            from RecruitmentDesignationVacancyEntity v
            join v.designationMst d
            left join d.levels l on upper(l.levelCode) = upper(v.levelCode)
            left join RecruitmentInterviewDetailEntity c on c.designationVacancy = v
              and c.agency.agencyId = :agencyId and c.active = true
              and not exists (select 1 from EmployeeEntity e
                              where e.preOnboarding.interviewDetail = c and upper(e.status) = 'RESIGNED')
            where v.notification.recruitmentNotificationId in :ids
              and upper(trim(d.category)) in :categories
            group by v.recruitmentDesignationVacancyId, v.notification.recruitmentNotificationId,
                     d.designationName, l.levelName, v.levelCode, v.numberOfVacancy
            order by v.recruitmentDesignationVacancyId
            """)
    List<AgencyVacancySummary> findAgencyVacancies(@Param("ids") Collection<Long> ids,
            @Param("categories") Collection<String> categories, @Param("agencyId") Long agencyId);

    @Query("select vacancy.notification.recruitmentNotificationId "
            + "from RecruitmentDesignationVacancyEntity vacancy "
            + "where vacancy.notification.recruitmentNotificationId in :notificationIds "
            + "group by vacancy.notification.recruitmentNotificationId "
            + "having count(vacancy.recruitmentDesignationVacancyId) > 0 "
            + "and sum(case when coalesce(vacancy.fillPost, 0) < coalesce(vacancy.numberOfVacancy, 0) "
            + "then 1 else 0 end) = 0")
    List<Long> findFullyFilledNotificationIds(@Param("notificationIds") Collection<Long> notificationIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select vacancy "
            + "from RecruitmentDesignationVacancyEntity vacancy "
            + "where vacancy.recruitmentDesignationVacancyId = :recruitmentDesignationVacancyId "
            + "and vacancy.notification.recruitmentNotificationId = :recruitmentNotificationId")
    Optional<RecruitmentDesignationVacancyEntity> findByIdForFinalDecisionUpdate(
            @Param("recruitmentDesignationVacancyId") Long recruitmentDesignationVacancyId,
            @Param("recruitmentNotificationId") Long recruitmentNotificationId);

    @Query("SELECT COALESCE(SUM(v.numberOfVacancy - v.fillPost), 0) FROM RecruitmentDesignationVacancyEntity v")
    long countTotalOpenPositions();
}
