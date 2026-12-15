package com.maharecruitment.gov.in.recruitment.repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.recruitment.entity.InternalVacancyPanelAssessmentEntity;
import com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoProgress;

@Repository
public interface InternalVacancyPanelAssessmentRepository extends JpaRepository<InternalVacancyPanelAssessmentEntity, Long> {

    List<InternalVacancyPanelAssessmentEntity> findByInterviewDetailRecruitmentInterviewDetailId(Long interviewDetailId);

    @Query("""
            select a from InternalVacancyPanelAssessmentEntity a
            left join fetch a.assessorUser
            left join fetch a.assessorEmployee employee
            left join fetch employee.user
            where a.interviewDetail.recruitmentInterviewDetailId in :ids and a.status = 'SUBMITTED'
            order by a.internalVacancyPanelAssessmentId desc
            """)
    List<InternalVacancyPanelAssessmentEntity> findSubmittedForCandidates(@Param("ids") List<Long> ids);

    @Query("""
            select new com.maharecruitment.gov.in.recruitment.service.model.InternalVacancyLevelTwoProgress(
                s.recruitmentInterviewDetail.recruitmentInterviewDetailId, s.workflowStatus,
                s.interviewDateTime, s.interviewTimeSlot, count(distinct member.panelUserId),
                count(distinct f.reviewerUserId), count(distinct member.panelUserId)
                    - count(distinct case when member.panelUserId = f.reviewerUserId then member.panelUserId end))
            from RecruitmentInternalLevelTwoScheduleEntity s
            left join s.panelMembers member
            left join RecruitmentInternalLevelTwoFeedbackEntity f on f.schedule = s
            where s.recruitmentInterviewDetail.recruitmentInterviewDetailId in :ids
            group by s.recruitmentInterviewDetail.recruitmentInterviewDetailId, s.workflowStatus,
                     s.interviewDateTime, s.interviewTimeSlot
            """)
    List<InternalVacancyLevelTwoProgress> findLevelTwoProgress(@Param("ids") List<Long> ids);

    @Query("select count(a) from InternalVacancyPanelAssessmentEntity a " +
           "where a.interviewDetail.recruitmentInterviewDetailId = :interviewDetailId " +
           "and a.status = 'SUBMITTED'")
    long countSubmittedAssessments(@Param("interviewDetailId") Long interviewDetailId);

    @Query("select avg(a.totalScore) from InternalVacancyPanelAssessmentEntity a " +
           "where a.interviewDetail.recruitmentInterviewDetailId = :interviewDetailId " +
           "and a.status = 'SUBMITTED'")
    Double calculateAverageScore(@Param("interviewDetailId") Long interviewDetailId);

    /**
     * Finds the assessment submitted by a specific panel member (identified by userId or employeeId)
     * for a given interview detail. This enforces panel-level data isolation so that each panel
     * can only see their own submitted marks.
     */
    @Query("select a from InternalVacancyPanelAssessmentEntity a " +
           "where a.interviewDetail.recruitmentInterviewDetailId = :interviewDetailId " +
           "and (" +
           "  (:userId is not null and a.assessorUser.id = :userId) " +
           "  or (:employeeId is not null and a.assessorEmployee.employeeId = :employeeId)" +
           ")")
    Optional<InternalVacancyPanelAssessmentEntity> findByInterviewDetailAndAssessor(
            @Param("interviewDetailId") Long interviewDetailId,
            @Param("userId") Long userId,
            @Param("employeeId") Long employeeId);

    @Query("select distinct a.interviewDetail.recruitmentInterviewDetailId " +
           "from InternalVacancyPanelAssessmentEntity a " +
           "where a.interviewDetail.recruitmentInterviewDetailId in :interviewDetailIds " +
           "and a.status = 'SUBMITTED' " +
           "and (" +
           "  (:userId is not null and a.assessorUser.id = :userId) " +
           "  or (:employeeId is not null and a.assessorEmployee.employeeId = :employeeId)" +
           ")")
    Set<Long> findSubmittedInterviewDetailIdsByAssessor(
            @Param("interviewDetailIds") Set<Long> interviewDetailIds,
            @Param("userId") Long userId,
            @Param("employeeId") Long employeeId);

    @Query("select case when count(assessment) > 0 then true else false end "
            + "from InternalVacancyPanelAssessmentEntity assessment "
            + "where assessment.interviewDetail.recruitmentNotification.internalVacancyOpening."
            + "internalVacancyOpeningId = :internalVacancyOpeningId "
            + "and upper(coalesce(assessment.status, 'SUBMITTED')) = 'SUBMITTED'")
    boolean existsSubmittedByInternalVacancyOpeningId(
            @Param("internalVacancyOpeningId") Long internalVacancyOpeningId);
}
