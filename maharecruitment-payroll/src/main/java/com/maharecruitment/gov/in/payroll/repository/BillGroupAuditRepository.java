package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.BillGroupAudit;

public interface BillGroupAuditRepository extends JpaRepository<BillGroupAudit, Long> {
    List<BillGroupAudit> findTop100ByBillGroupIdOrderByActedAtDescIdDesc(Long groupId);
}
