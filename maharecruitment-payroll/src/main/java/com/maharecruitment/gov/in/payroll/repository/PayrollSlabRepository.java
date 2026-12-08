package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayrollSlab;

public interface PayrollSlabRepository extends JpaRepository<PayrollSlab, Long> {
    List<PayrollSlab> findBySlabGroupIgnoreCaseAndActiveTrueOrderByFromAmountAsc(String slabGroup);

    List<PayrollSlab> findAllByOrderBySlabGroupAscFromAmountAsc();
}
