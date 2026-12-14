package com.maharecruitment.gov.in.payroll.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;

public interface EmployeeSalaryRepository extends JpaRepository<EmployeeSalary, Long> {

    List<EmployeeSalary> findAllByOrderByEmployeeIdAscEffectiveFromDesc();

    List<EmployeeSalary> findByEmployeeIdInAndEffectiveFromBetweenAndActiveTrue(java.util.Collection<Long> employeeIds,
            LocalDate from, LocalDate to);

    @Query("select max(s.updatedDate) from EmployeeSalary s")
    java.time.LocalDateTime latestChange();

    @Query("select s from EmployeeSalary s left join fetch s.structure where s.active = true and s.effectiveFrom <= :monthEnd "
            + "and (s.effectiveTo is null or s.effectiveTo >= :monthStart) "
            + "order by s.employeeId, s.effectiveFrom desc, s.id desc")
    List<EmployeeSalary> findEffective(@Param("monthStart") LocalDate monthStart, @Param("monthEnd") LocalDate monthEnd);
}
