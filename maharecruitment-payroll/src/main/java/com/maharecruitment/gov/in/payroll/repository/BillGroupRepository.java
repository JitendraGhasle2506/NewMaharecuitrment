package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.BillGroup;

public interface BillGroupRepository extends JpaRepository<BillGroup, Long> {
    List<BillGroup> findAllByOrderByNameAsc();

    List<BillGroup> findByActiveTrueOrderByNameAsc();

    Optional<BillGroup> findByNameIgnoreCase(String name);
}
