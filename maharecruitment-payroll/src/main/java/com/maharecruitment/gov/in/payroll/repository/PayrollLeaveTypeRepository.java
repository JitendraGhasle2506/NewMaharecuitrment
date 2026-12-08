package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;

public interface PayrollLeaveTypeRepository extends JpaRepository<PayrollLeaveType, Long> {
    List<PayrollLeaveType> findByActiveTrueOrderByPriorityAscIdAsc();

    List<PayrollLeaveType> findAllByOrderByPriorityAscIdAsc();
}
