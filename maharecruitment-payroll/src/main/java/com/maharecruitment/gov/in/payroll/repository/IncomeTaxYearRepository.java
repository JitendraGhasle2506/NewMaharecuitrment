package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear;

public interface IncomeTaxYearRepository extends JpaRepository<IncomeTaxYear, Long> {

    List<IncomeTaxYear> findAllByOrderByFinancialYearDescRegimeAsc();

    List<IncomeTaxYear> findByFinancialYearAndActiveTrueOrderByRegimeAsc(String financialYear);

    Optional<IncomeTaxYear> findFirstByFinancialYearAndRegimeAndActiveTrue(String financialYear, String regime);

    boolean existsByFinancialYearAndRegime(String financialYear, String regime);
}
