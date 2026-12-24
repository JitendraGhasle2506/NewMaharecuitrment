package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.IncomeTaxSlab;

public interface IncomeTaxSlabRepository extends JpaRepository<IncomeTaxSlab, Long> {

    List<IncomeTaxSlab> findByFinancialYearIdAndActiveTrueOrderByMinIncomeAsc(Long financialYearId);
}
