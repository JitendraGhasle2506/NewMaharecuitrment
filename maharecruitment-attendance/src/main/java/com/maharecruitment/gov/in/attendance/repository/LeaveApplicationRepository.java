package com.maharecruitment.gov.in.attendance.repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.maharecruitment.gov.in.attendance.entity.LeaveApplicationEntity;

import jakarta.persistence.LockModeType;

@Repository
public interface LeaveApplicationRepository extends JpaRepository<LeaveApplicationEntity, Long> {

    List<LeaveApplicationEntity> findByEmployeeIdOrderByApplicationDateDesc(Long employeeId);

    /** Dashboard summary: three most recent applications, without loading the whole history. */
    List<LeaveApplicationEntity> findTop3ByEmployeeIdOrderByStartDateDesc(Long employeeId);

    /** Dashboard summary: [status, count] rows computed in the database. */
    @Query("select upper(trim(l.status)), count(l) from LeaveApplicationEntity l "
            + "where l.employeeId = :employeeId group by upper(trim(l.status))")
    List<Object[]> countByStatusForEmployee(@Param("employeeId") Long employeeId);

    List<LeaveApplicationEntity> findByEmployeeIdInAndStatusOrderByApplicationDateDesc(List<Long> employeeIds, String status);
    
    List<LeaveApplicationEntity> findByEmployeeIdInAndStatusInOrderByApplicationDateDesc(List<Long> employeeIds, List<String> statuses);

    /**
     * Pending requests the approver acts on at their stored stage, plus every request of their team
     * (all levels below them). Whether a visible request is actionable is decided in the service.
     */
    @Query("""
            select leave from LeaveApplicationEntity leave
            left join EmployeeEntity employee on employee.employeeId = leave.employeeId
            where leave.status = :status
              and (
                    (leave.approvalStage = 'MANAGER' and leave.managerApproverUserId = :actorUserId)
                 or (leave.approvalStage = 'HOD' and leave.hodApproverUserId = :actorUserId)
                 or (upper(trim(employee.recruitmentType)) = 'INTERNAL'
                     and leave.approvalStage in ('MANAGER', 'HOD')
                     and (leave.managerApproverUserId = :actorUserId or leave.hodApproverUserId = :actorUserId))
                 or leave.employeeId in :teamEmployeeIds
              )
            order by leave.applicationDate desc
            """)
    List<LeaveApplicationEntity> findPendingForApprover(
            @Param("actorUserId") Long actorUserId,
            @Param("teamEmployeeIds") Collection<Long> teamEmployeeIds,
            @Param("status") String status);

    @Query("""
            select leave from LeaveApplicationEntity leave
            join EmployeeEntity employee on employee.employeeId = leave.employeeId
            left join employee.designation designation
            where leave.status = 'PENDING'
              and (
                    (leave.approvalStage = 'MANAGER' and leave.managerApproverUserId = :actorUserId)
                 or (leave.approvalStage = 'HOD' and leave.hodApproverUserId = :actorUserId)
                 or (upper(trim(employee.recruitmentType)) = 'INTERNAL'
                     and leave.approvalStage in ('MANAGER', 'HOD')
                     and (leave.managerApproverUserId = :actorUserId or leave.hodApproverUserId = :actorUserId))
                 or leave.employeeId in :teamEmployeeIds
              )
              and (:searchPattern is null
                   or upper(employee.fullName) like :searchPattern
                   or upper(employee.employeeCode) like :searchPattern
                   or upper(designation.designationName) like :searchPattern)
              and (:searchDate is null
                   or (leave.startDate <= :searchDate and leave.endDate >= :searchDate)
                   or leave.compOffWorkDate = :searchDate)
            order by leave.applicationDate desc
            """)
    List<LeaveApplicationEntity> findPendingForApproverFiltered(
            @Param("actorUserId") Long actorUserId,
            @Param("teamEmployeeIds") Collection<Long> teamEmployeeIds,
            @Param("searchPattern") String searchPattern,
            @Param("searchDate") LocalDate searchDate);

    @Query("""
            select leave from LeaveApplicationEntity leave
            join EmployeeEntity employee on employee.employeeId = leave.employeeId
            left join employee.designation designation
            where leave.status = 'PENDING' and leave.employeeId in :employeeIds
              and (:searchPattern is null or upper(employee.fullName) like :searchPattern
                   or upper(employee.employeeCode) like :searchPattern or upper(designation.designationName) like :searchPattern)
              and (:searchDate is null or (leave.startDate <= :searchDate and leave.endDate >= :searchDate)
                   or leave.compOffWorkDate = :searchDate)
            order by leave.applicationDate desc
            """)
    List<LeaveApplicationEntity> findPendingAdditionalChargeCandidates(@Param("employeeIds") Collection<Long> employeeIds,
            @Param("searchPattern") String searchPattern, @Param("searchDate") LocalDate searchDate);

    @Query("""
            select leave from LeaveApplicationEntity leave
            where (leave.status in :statuses
                   or (leave.status = 'PENDING' and leave.managerDecisionByUserId = :actorUserId))
              and (
                    leave.managerDecisionByUserId = :actorUserId
                 or leave.hodDecisionByUserId = :actorUserId
                 or leave.managerApproverUserId = :actorUserId
                 or leave.hodApproverUserId = :actorUserId
                 or leave.employeeId in :teamEmployeeIds
              )
            order by leave.applicationDate desc
            """)
    List<LeaveApplicationEntity> findProcessedForApprover(
            @Param("actorUserId") Long actorUserId,
            @Param("teamEmployeeIds") Collection<Long> teamEmployeeIds,
            @Param("statuses") Collection<String> statuses);

    @Query(value = """
            select leave from LeaveApplicationEntity leave
            join EmployeeEntity employee on employee.employeeId = leave.employeeId
            left join employee.designation designation
            where (leave.status in ('APPROVED', 'REJECTED')
                   or (leave.status = 'PENDING' and leave.managerDecisionByUserId = :actorUserId))
              and (
                    leave.managerDecisionByUserId = :actorUserId
                 or leave.hodDecisionByUserId = :actorUserId
                 or leave.managerApproverUserId = :actorUserId
                 or leave.hodApproverUserId = :actorUserId
                 or leave.employeeId in :teamEmployeeIds
              )
              and (:searchPattern is null
                   or upper(employee.fullName) like :searchPattern
                   or upper(employee.employeeCode) like :searchPattern
                   or upper(designation.designationName) like :searchPattern)
              and (:searchDate is null
                   or (leave.startDate <= :searchDate and leave.endDate >= :searchDate)
                   or leave.compOffWorkDate = :searchDate)
            order by leave.applicationDate desc
            """,
            countQuery = """
            select count(leave) from LeaveApplicationEntity leave
            join EmployeeEntity employee on employee.employeeId = leave.employeeId
            left join employee.designation designation
            where (leave.status in ('APPROVED', 'REJECTED')
                   or (leave.status = 'PENDING' and leave.managerDecisionByUserId = :actorUserId))
              and (
                    leave.managerDecisionByUserId = :actorUserId
                 or leave.hodDecisionByUserId = :actorUserId
                 or leave.managerApproverUserId = :actorUserId
                 or leave.hodApproverUserId = :actorUserId
                 or leave.employeeId in :teamEmployeeIds
              )
              and (:searchPattern is null
                   or upper(employee.fullName) like :searchPattern
                   or upper(employee.employeeCode) like :searchPattern
                   or upper(designation.designationName) like :searchPattern)
              and (:searchDate is null
                   or (leave.startDate <= :searchDate and leave.endDate >= :searchDate)
                   or leave.compOffWorkDate = :searchDate)
            """)
    Page<LeaveApplicationEntity> findProcessedForApproverPage(
            @Param("actorUserId") Long actorUserId,
            @Param("teamEmployeeIds") Collection<Long> teamEmployeeIds,
            @Param("searchPattern") String searchPattern,
            @Param("searchDate") LocalDate searchDate,
            Pageable pageable);

    List<LeaveApplicationEntity> findByEmployeeIdAndStatus(Long employeeId, String status);

    List<LeaveApplicationEntity> findByEmployeeIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long employeeId,
            String status,
            LocalDate endDate,
            LocalDate startDate);

    @Query("select leave from LeaveApplicationEntity leave "
            + "where leave.employeeId in :employeeIds "
            + "and upper(leave.status) = 'APPROVED' "
            + "and leave.startDate <= :endDate "
            + "and leave.endDate >= :startDate")
    List<LeaveApplicationEntity> findApprovedOverlappingPeriod(
            @Param("employeeIds") Collection<Long> employeeIds,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("""
            select leave from LeaveApplicationEntity leave
            join EmployeeEntity employee on employee.employeeId = leave.employeeId
            where employee.agency.agencyId = :agencyId
              and leave.employeeId in :employeeIds
              and upper(trim(leave.status)) = 'APPROVED'
              and leave.startDate <= :endDate
              and leave.endDate >= :startDate
            order by leave.startDate, leave.leaveId
            """)
    List<LeaveApplicationEntity> findApprovedForAgencyPeriod(
            @Param("agencyId") Long agencyId,
            @Param("employeeIds") Collection<Long> employeeIds,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    boolean existsByEmployeeIdAndCompOffWorkDateAndStatusIn(
            Long employeeId,
            LocalDate compOffWorkDate,
            Collection<String> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select leave from LeaveApplicationEntity leave where leave.leaveId = :leaveId")
    Optional<LeaveApplicationEntity> findByLeaveIdForUpdate(@Param("leaveId") Long leaveId);
}
