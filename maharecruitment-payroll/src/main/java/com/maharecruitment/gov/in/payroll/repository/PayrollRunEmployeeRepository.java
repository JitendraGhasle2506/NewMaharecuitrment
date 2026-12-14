package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;

public interface PayrollRunEmployeeRepository extends JpaRepository<PayrollRunEmployee, Long> {

    @Query("select distinct e from PayrollRunEmployee e left join fetch e.components "
            + "where e.run.id = :runId order by e.employeeName, e.id")
    List<PayrollRunEmployee> findDetailedByRunId(@Param("runId") Long runId);

    @Query("select distinct e from PayrollRunEmployee e join fetch e.run left join fetch e.components "
            + "where e.id = :id")
    Optional<PayrollRunEmployee> findDetailedById(@Param("id") Long id);

    @Query("select e from PayrollRunEmployee e join fetch e.run r where e.employeeId = :employeeId "
            + "and r.status = :status order by r.year desc, r.month desc")
    List<PayrollRunEmployee> findForEmployeeWithRunStatus(
            @Param("employeeId") Long employeeId, @Param("status") RunStatus status);

    List<PayrollRunEmployee> findByRunId(Long runId);

    /** Bulk delete of a bill's component lines (one statement instead of one per row). */
    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from PayrollRunComponent c where c.runEmployee.id in "
            + "(select e.id from PayrollRunEmployee e where e.run.id = :runId)")
    void deleteComponentsByRunId(@Param("runId") Long runId);

    @org.springframework.data.jpa.repository.Modifying
    @Query("delete from PayrollRunEmployee e where e.run.id = :runId")
    void deleteLinesByRunId(@Param("runId") Long runId);

    /** Same, then empties the persistence context so lines loaded earlier in the transaction are not flushed again. */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PayrollRunEmployee e where e.run.id = :runId")
    void deleteLinesByRunIdAndClear(@Param("runId") Long runId);

    /**
     * Component codes already paid to employees of the month by other live regular or supplementary bills, so the
     * same component is never paid twice for the same employee and month. Rows: employee id, component code, bill number.
     */
    @Query("select e.employeeId, c.code, r.billNumber from PayrollRunComponent c join c.runEmployee e join e.run r "
            + "where r.year = :year and r.month = :month and r.id <> :runId and r.status <> :cancelled "
            + "and (r.billType is null or r.billType <> :arrears) and e.lineStatus <> 'ERROR' and c.earnedAmount <> 0")
    List<Object[]> findPaidComponents(@Param("year") int year, @Param("month") int month, @Param("runId") Long runId,
            @Param("cancelled") RunStatus cancelled,
            @Param("arrears") com.maharecruitment.gov.in.payroll.entity.BillType arrears);

    /** Lines of every live regular/supplementary bill of the month, with components (for the change statement). */
    @Query("select distinct e from PayrollRunEmployee e join fetch e.run r left join fetch e.components "
            + "where r.year = :year and r.month = :month and r.status <> :cancelled "
            + "and (r.billType is null or r.billType <> :arrears) and e.lineStatus <> 'ERROR'")
    List<PayrollRunEmployee> findForPeriod(@Param("year") int year, @Param("month") int month,
            @Param("cancelled") RunStatus cancelled,
            @Param("arrears") com.maharecruitment.gov.in.payroll.entity.BillType arrears);
}
