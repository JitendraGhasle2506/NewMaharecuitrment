package com.maharecruitment.gov.in.payroll.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.BillGroupMember;

public interface BillGroupMemberRepository extends JpaRepository<BillGroupMember, Long> {

    List<BillGroupMember> findByBillGroupIdAndActiveTrueOrderByEffectiveFromDescIdDesc(Long groupId);

    @Query("select count(m) from BillGroupMember m where m.billGroup.id = :groupId and m.active = true "
            + "and (m.effectiveTo is null or m.effectiveTo >= :today)")
    long countCurrent(@Param("groupId") Long groupId, @Param("today") LocalDate today);

    /** Members of the group whose period touches the given month. */
    @Query("select m from BillGroupMember m where m.billGroup.id = :groupId and m.active = true "
            + "and m.effectiveFrom <= :monthEnd and (m.effectiveTo is null or m.effectiveTo >= :monthStart)")
    List<BillGroupMember> findEffective(@Param("groupId") Long groupId, @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd);

    /** Active rows of one employee in one group; the caller checks the periods for overlap. */
    List<BillGroupMember> findByBillGroupIdAndEmployeeIdAndActiveTrue(Long groupId, Long employeeId);
}
