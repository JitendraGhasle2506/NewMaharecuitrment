package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.LeavePolicy;

public interface LeavePolicyRepository extends JpaRepository<LeavePolicy, Long> {
    List<LeavePolicy> findByActiveTrue();

    List<LeavePolicy> findAllByOrderByLeaveTypeCodeAscIdAsc();
}
