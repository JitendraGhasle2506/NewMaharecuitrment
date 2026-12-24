package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxCalculation;

public interface EmployeeTaxCalculationRepository extends JpaRepository<EmployeeTaxCalculation, Long> {

    /** Newest first, so the first row seen per employee is the latest calculation. */
    List<EmployeeTaxCalculation> findByFinancialYearOrderByIdDesc(String financialYear);

    List<EmployeeTaxCalculation> findByEmployeeIdAndFinancialYearOrderByIdDesc(Long employeeId, String financialYear);

    @Modifying
    @Query("delete from EmployeeTaxCalculation c where c.runId = :runId")
    void deleteByRunId(@Param("runId") Long runId);
}
