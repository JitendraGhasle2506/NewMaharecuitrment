package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayrollBillDeletion;

public interface PayrollBillDeletionRepository extends JpaRepository<PayrollBillDeletion, Long> {
    List<PayrollBillDeletion> findTop200ByOrderByActedAtDescIdDesc();
}
