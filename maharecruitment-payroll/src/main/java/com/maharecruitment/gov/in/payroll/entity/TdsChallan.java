package com.maharecruitment.gov.in.payroll.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** The challan by which the TDS deducted in one month was deposited. Form 16 Part A lists these. */
@Getter
@Setter
@Entity
@Table(name = "payroll_tds_challan", indexes = @Index(name = "idx_payroll_tds_challan", columnList = "financial_year,deduction_year,deduction_month"))
public class TdsChallan extends PayrollBaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "financial_year", nullable = false, length = 9)
    private String financialYear;

    /** The month in which the tax was deducted from salary. */
    @Column(name = "deduction_year", nullable = false)
    private int deductionYear;

    @Column(name = "deduction_month", nullable = false)
    private int deductionMonth;

    /** Seven digit BSR code of the bank branch. */
    @Column(name = "bsr_code", nullable = false, length = 7)
    private String bsrCode;

    /** Challan serial number. */
    @Column(name = "challan_serial", nullable = false, length = 10)
    private String challanSerial;

    @Column(name = "deposit_date", nullable = false)
    private LocalDate depositDate;

    /** Total of the challan, for reference; the certificate shows each employee's own part. */
    @Column(name = "challan_amount", precision = 18, scale = 2)
    private BigDecimal challanAmount;

    @Column(name = "remarks", length = 200)
    private String remarks;
}
