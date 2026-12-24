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
}
