package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.TdsChallan;

public interface TdsChallanRepository extends JpaRepository<TdsChallan, Long> {

    List<TdsChallan> findByFinancialYearAndActiveTrueOrderByDeductionYearAscDeductionMonthAsc(String financialYear);

    Optional<TdsChallan> findFirstByFinancialYearAndDeductionYearAndDeductionMonthAndActiveTrue(String financialYear,
            int deductionYear, int deductionMonth);
}
