package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayrollBank;

public interface PayrollBankRepository extends JpaRepository<PayrollBank, Long> {
    List<PayrollBank> findAllByOrderByNameAsc();

    List<PayrollBank> findByActiveTrueOrderByNameAsc();
}
