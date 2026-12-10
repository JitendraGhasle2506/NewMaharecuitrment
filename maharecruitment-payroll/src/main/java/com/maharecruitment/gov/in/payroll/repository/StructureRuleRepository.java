package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.StructureRule;

public interface StructureRuleRepository extends JpaRepository<StructureRule, Long> {
    List<StructureRule> findByStructureIdAndActiveTrueOrderBySequenceAscIdAsc(Long structureId);

    List<StructureRule> findAllByOrderByStructureIdAscSequenceAscIdAsc();

    @org.springframework.data.jpa.repository.Query("select max(r.updatedDate) from StructureRule r")
    java.time.LocalDateTime latestChange();
}
