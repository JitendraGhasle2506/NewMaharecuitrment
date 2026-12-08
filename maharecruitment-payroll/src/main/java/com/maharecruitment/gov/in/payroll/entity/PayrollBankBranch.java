package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** One branch of a bank. The IFSC code identifies it, so it is unique. */
@Getter
@Setter
@Entity
@Table(name = "payroll_bank_branch", uniqueConstraints = @UniqueConstraint(columnNames = "ifsc"))
public class PayrollBankBranch extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "bank_id", nullable = false)
    private PayrollBank bank;

    @Column(name = "branch_name", nullable = false, length = 150)
    private String branchName;

    @Column(name = "ifsc", nullable = false, length = 11)
    private String ifsc;

    @Column(name = "address", length = 300)
    private String address;
}
