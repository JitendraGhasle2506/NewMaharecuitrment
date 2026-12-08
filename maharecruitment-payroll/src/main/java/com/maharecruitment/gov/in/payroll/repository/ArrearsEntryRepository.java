package com.maharecruitment.gov.in.payroll.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.ArrearsEntry;

public interface ArrearsEntryRepository extends JpaRepository<ArrearsEntry, Long> {

    @Query("select a from ArrearsEntry a join fetch a.component where a.active = true "
            + "order by a.createdDate desc, a.id desc")
    List<ArrearsEntry> findAllActive();

    /** Approved arrears of the employees that no bill has paid yet. */
    @Query("select a from ArrearsEntry a join fetch a.component where a.active = true and a.status = 'APPROVED' "
            + "and a.paidRunId is null and a.employeeId in :ids order by a.employeeId, a.periodFrom, a.id")
    List<ArrearsEntry> findPayable(@Param("ids") Collection<Long> ids);

    @Modifying
    @Query("update ArrearsEntry a set a.paidRunId = null where a.paidRunId = :runId")
    void release(@Param("runId") Long runId);
}
