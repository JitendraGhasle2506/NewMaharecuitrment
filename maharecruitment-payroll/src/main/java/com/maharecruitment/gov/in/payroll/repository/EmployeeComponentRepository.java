package com.maharecruitment.gov.in.payroll.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;

public interface EmployeeComponentRepository extends JpaRepository<EmployeeComponent, Long> {

    List<EmployeeComponent> findAllByOrderByEmployeeIdAscEffectiveFromDesc();

    List<EmployeeComponent> findByEmployeeIdInAndEffectiveFromBetweenAndActiveTrue(java.util.Collection<Long> employeeIds,
            LocalDate from, LocalDate to);

    @Query("select max(c.updatedDate) from EmployeeComponent c")
    java.time.LocalDateTime latestChange();

    /** Active rows whose period touches the month; the component must be active too. */
    @Query("select c from EmployeeComponent c join fetch c.component where c.active = true and c.component.active = true "
            + "and c.effectiveFrom <= :monthEnd and (c.effectiveTo is null or c.effectiveTo >= :monthStart) "
            + "order by c.employeeId, c.component.displayOrder, c.id")
    List<EmployeeComponent> findEffective(@Param("monthStart") LocalDate monthStart, @Param("monthEnd") LocalDate monthEnd);
}
