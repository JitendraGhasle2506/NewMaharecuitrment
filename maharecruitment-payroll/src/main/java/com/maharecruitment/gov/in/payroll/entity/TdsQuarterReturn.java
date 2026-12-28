package com.maharecruitment.gov.in.payroll.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Receipt (token) number of the quarterly TDS return (Form 24Q), printed per quarter on Form 16 Part A. */
@Getter
@Setter
@Entity
@Table(name = "payroll_tds_quarter", uniqueConstraints = @UniqueConstraint(name = "uk_payroll_tds_quarter", columnNames = { "financial_year", "quarter" }))
public class TdsQuarterReturn extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "financial_year", nullable = false, length = 9)
    private String financialYear;

    /** 1 = April to June, 2 = July to September, 3 = October to December, 4 = January to March. */
    @Column(name = "quarter", nullable = false)
    private int quarter;

    @Column(name = "receipt_number", nullable = false, length = 30)
    private String receiptNumber;
}
