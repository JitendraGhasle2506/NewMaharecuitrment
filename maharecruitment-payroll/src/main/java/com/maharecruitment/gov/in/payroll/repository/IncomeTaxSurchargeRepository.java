package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.IncomeTaxSurcharge;

public interface IncomeTaxSurchargeRepository extends JpaRepository<IncomeTaxSurcharge, Long> {

    List<IncomeTaxSurcharge> findByFinancialYearIdAndActiveTrueOrderByThresholdIncomeAsc(Long financialYearId);
}
