package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** The bank account an employee's salary is paid into: one account per employee, changed by editing the row. */
@Getter
@Setter
@Entity
@Table(name = "payroll_employee_bank_account", uniqueConstraints = @UniqueConstraint(columnNames = "employee_id"))
public class EmployeeBankAccount extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_id", nullable = false)
    private Long employeeId;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private PayrollBankBranch branch;

    @Column(name = "account_number", nullable = false, length = 30)
    private String accountNumber;

    /** Name as it appears on the account, if it differs from the employee's name. */
    @Column(name = "account_holder", length = 150)
    private String accountHolder;
}
