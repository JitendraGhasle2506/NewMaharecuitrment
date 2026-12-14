package com.maharecruitment.gov.in.workorder.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.workorder.entity.WorkOrderSequenceEntity;

import jakarta.persistence.LockModeType;

public interface WorkOrderSequenceRepository extends JpaRepository<WorkOrderSequenceEntity, Long> {

    @Modifying
    @Query(value = """
            insert into work_order_sequence (sequence_key, last_sequence)
            values (:sequenceKey, 0)
            on conflict (sequence_key) do nothing
            """, nativeQuery = true)
    void initializeSequence(@Param("sequenceKey") String sequenceKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select sequence from WorkOrderSequenceEntity sequence where sequence.sequenceKey = :sequenceKey")
    Optional<WorkOrderSequenceEntity> findBySequenceKeyForUpdate(@Param("sequenceKey") String sequenceKey);
}
