package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxDeclaration;

public interface EmployeeTaxDeclarationRepository extends JpaRepository<EmployeeTaxDeclaration, Long> {

    Optional<EmployeeTaxDeclaration> findFirstByEmployeeIdAndFinancialYearAndActiveTrue(Long employeeId, String financialYear);

    List<EmployeeTaxDeclaration> findByFinancialYearAndActiveTrueOrderByEmployeeIdAsc(String financialYear);
}
