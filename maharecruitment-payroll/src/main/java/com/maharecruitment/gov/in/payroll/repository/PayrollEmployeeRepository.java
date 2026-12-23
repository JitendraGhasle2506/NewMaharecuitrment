package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** The only door payroll uses to read employees: MAHAIT only, never INTERNAL or EXTERNAL. */
public interface PayrollEmployeeRepository extends JpaRepository<EmployeeEntity, Long> {

    @Query("select e from EmployeeEntity e left join fetch e.designation "
            + "where upper(trim(coalesce(e.recruitmentType, ''))) = 'MAHAIT' "
            + "order by lower(e.fullName), e.employeeId")
    List<EmployeeEntity> findAllMahait();

    /** MAHAIT employees whose status is ACTIVE (excludes RESIGNED, INACTIVE, etc.). */
    @Query("select e from EmployeeEntity e left join fetch e.designation "
            + "where upper(trim(coalesce(e.recruitmentType, ''))) = 'MAHAIT' "
            + "and upper(trim(coalesce(e.status, ''))) = 'ACTIVE' "
            + "order by lower(e.fullName), e.employeeId")
    List<EmployeeEntity> findActiveMahait();
}
