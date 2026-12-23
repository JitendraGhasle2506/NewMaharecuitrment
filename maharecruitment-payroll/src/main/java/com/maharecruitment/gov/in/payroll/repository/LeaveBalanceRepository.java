package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    List<LeaveBalance> findAllByOrderByYearDescMonthDescEmployeeIdAscLeaveTypeCodeAsc();

    @Query("select distinct b.year from LeaveBalance b")
    List<Integer> findDistinctYears();

    List<LeaveBalance> findByYearAndMonthAndActiveTrueOrderByIdAsc(int year, int month);

    /** Active hand-entered rows for the same employee, leave type and month (used to block duplicates). */
    List<LeaveBalance> findByEmployeeIdAndLeaveTypeCodeAndYearAndMonthAndSourceAndActiveTrue(
            Long employeeId, String leaveTypeCode, int year, int month, String source);

    /** Latest hand-entered balance change; rows written by payroll runs themselves are not counted. */
    @Query("select max(b.updatedDate) from LeaveBalance b where b.source = 'MANUAL'")
    java.time.LocalDateTime latestManualChange();

    /** Employees whose leave ledger for the month is already written by another bill. */
    @Query("select distinct b.employeeId from LeaveBalance b where b.year = :year and b.month = :month "
            + "and b.runId is not null and b.runId <> :runId and b.employeeId in :ids")
    List<Long> employeesWithLedger(@Param("ids") List<Long> ids, @Param("year") int year, @Param("month") int month,
            @Param("runId") Long runId);

    @Modifying
    @Query("delete from LeaveBalance b where b.runId = :runId")
    void deleteByRunId(@Param("runId") Long runId);

    /** Balance rows of the employees before (and excluding) the given period, newest first. */
    @Query("select b from LeaveBalance b where b.active = true and b.employeeId in :ids "
            + "and (b.year < :year or (b.year = :year and b.month < :month)) "
            + "order by b.employeeId, b.leaveTypeCode, b.year desc, b.month desc, b.id desc")
    List<LeaveBalance> findBefore(@Param("ids") List<Long> ids, @Param("year") int year, @Param("month") int month);
}
