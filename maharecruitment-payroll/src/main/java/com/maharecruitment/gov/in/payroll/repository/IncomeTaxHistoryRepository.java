package com.maharecruitment.gov.in.payroll.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;

/** Read-only view of what earlier bills already paid and deducted, for the year's tax projection. */
public interface IncomeTaxHistoryRepository extends Repository<PayrollRunEmployee, Long> {

    /**
     * Payable lines of the employee in the financial year (April of {@code startYear} to March of the next year),
     * other than cancelled bills and the bill being regenerated. Columns: line id, run id, year, month, bill type,
     * earned gross.
     */
    @Query("select e.id, r.id, r.year, r.month, r.billType, e.grossEarned from PayrollRunEmployee e join e.run r "
            + "where e.employeeId = :employeeId and r.status <> :cancelled and e.lineStatus <> 'ERROR' "
            + "and r.id <> :excludeRunId "
            + "and ((r.year = :startYear and r.month >= 4) or (r.year = :endYear and r.month <= 3))")
    List<Object[]> findLines(@Param("employeeId") Long employeeId, @Param("startYear") int startYear,
            @Param("endYear") int endYear, @Param("excludeRunId") Long excludeRunId,
            @Param("cancelled") RunStatus cancelled);

    /** Components of those lines. Columns: line id, code, type, earned amount. */
    @Query("select c.runEmployee.id, c.code, c.type, c.earnedAmount from PayrollRunComponent c "
            + "where c.runEmployee.id in :lineIds")
    List<Object[]> findComponents(@Param("lineIds") Collection<Long> lineIds);

    /**
     * Payable lines of the employee in the financial year on bills of the given statuses (final bills for Form 16).
     * Columns: line id, year, month, earned gross, run status.
     */
    @Query("select e.id, r.year, r.month, e.grossEarned, r.status from PayrollRunEmployee e join e.run r "
            + "where e.employeeId = :employeeId and r.status in :statuses and e.lineStatus <> 'ERROR' "
            + "and ((r.year = :startYear and r.month >= 4) or (r.year = :endYear and r.month <= 3))")
    List<Object[]> findLinesWithStatus(@Param("employeeId") Long employeeId, @Param("startYear") int startYear,
            @Param("endYear") int endYear, @Param("statuses") Collection<RunStatus> statuses);

    /** Same lines on bills that are not cancelled; used to tell whether a bill of the year is still open. */
    @Query("select count(e) from PayrollRunEmployee e join e.run r where e.employeeId = :employeeId "
            + "and r.status not in :ignored and e.lineStatus <> 'ERROR' "
            + "and ((r.year = :startYear and r.month >= 4) or (r.year = :endYear and r.month <= 3))")
    long countLines(@Param("employeeId") Long employeeId, @Param("startYear") int startYear,
            @Param("endYear") int endYear, @Param("ignored") Collection<RunStatus> ignored);

    /** Components with names. Columns: line id, code, name, type, earned amount. */
    @Query("select c.runEmployee.id, c.code, c.name, c.type, c.earnedAmount from PayrollRunComponent c "
            + "where c.runEmployee.id in :lineIds")
    List<Object[]> findComponentsNamed(@Param("lineIds") Collection<Long> lineIds);
}
