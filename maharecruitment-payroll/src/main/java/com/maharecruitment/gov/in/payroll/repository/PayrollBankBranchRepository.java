package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayrollBankBranch;

public interface PayrollBankBranchRepository extends JpaRepository<PayrollBankBranch, Long> {
    List<PayrollBankBranch> findAllByOrderByBankNameAscBranchNameAsc();

    List<PayrollBankBranch> findByActiveTrueOrderByBankNameAscBranchNameAsc();

    boolean existsByIfscIgnoreCase(String ifsc);
}
