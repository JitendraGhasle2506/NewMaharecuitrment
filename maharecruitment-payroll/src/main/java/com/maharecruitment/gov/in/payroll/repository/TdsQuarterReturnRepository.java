package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.TdsQuarterReturn;

public interface TdsQuarterReturnRepository extends JpaRepository<TdsQuarterReturn, Long> {

    List<TdsQuarterReturn> findByFinancialYearAndActiveTrueOrderByQuarterAsc(String financialYear);

    Optional<TdsQuarterReturn> findFirstByFinancialYearAndQuarter(String financialYear, int quarter);
}
