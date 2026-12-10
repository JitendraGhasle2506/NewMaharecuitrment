package com.maharecruitment.gov.in.payroll.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.maharecruitment.gov.in.payroll.entity.EmployeeBankAccount;

public interface EmployeeBankAccountRepository extends JpaRepository<EmployeeBankAccount, Long> {
    List<EmployeeBankAccount> findAllByOrderByEmployeeIdAsc();

    boolean existsByEmployeeId(Long employeeId);
}
