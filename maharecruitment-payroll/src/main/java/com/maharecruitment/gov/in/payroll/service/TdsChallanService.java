package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.TdsChallan;
import com.maharecruitment.gov.in.payroll.entity.TdsQuarterReturn;
import com.maharecruitment.gov.in.payroll.repository.TdsChallanRepository;
import com.maharecruitment.gov.in.payroll.repository.TdsQuarterReturnRepository;

/** The deposit details Form 16 Part A prints: one challan per month of deduction and one return receipt per quarter. */
@Service
@Transactional
public class TdsChallanService {

    private final TdsChallanRepository challanRepository;
    private final TdsQuarterReturnRepository quarterRepository;

    public TdsChallanService(TdsChallanRepository challanRepository, TdsQuarterReturnRepository quarterRepository) {
        this.challanRepository = challanRepository;
        this.quarterRepository = quarterRepository;
    }

    @Transactional(readOnly = true)
    public List<TdsChallan> challans(String financialYear) {
        return challanRepository.findByFinancialYearAndActiveTrueOrderByDeductionYearAscDeductionMonthAsc(financialYear);
    }

    @Transactional(readOnly = true)
    public List<TdsQuarterReturn> quarters(String financialYear) {
        return quarterRepository.findByFinancialYearAndActiveTrueOrderByQuarterAsc(financialYear);
    }

    /** Adds or replaces the challan of a month. The month must fall inside the financial year. */
    public TdsChallan saveChallan(String financialYear, YearMonth deductionMonth, String bsrCode, String challanSerial,
            LocalDate depositDate, BigDecimal amount, String remarks, String actor) {
        String fy = IncomeTaxService.requireFinancialYear(financialYear);
        int start = IncomeTaxService.startYearOf(fy);
        if (deductionMonth.isBefore(YearMonth.of(start, 4)) || deductionMonth.isAfter(YearMonth.of(start + 1, 3))) {
            throw new IllegalArgumentException("The month " + deductionMonth + " is not in the financial year " + fy);
        }
        String bsr = bsrCode == null ? "" : bsrCode.trim();
        if (!bsr.matches("\\d{7}")) {
            throw new IllegalArgumentException("BSR code must be 7 digits");
        }
        String serial = challanSerial == null ? "" : challanSerial.trim();
        if (serial.isEmpty() || serial.length() > 10) {
            throw new IllegalArgumentException("Challan serial number is required (up to 10 characters)");
        }
        if (depositDate == null) {
            throw new IllegalArgumentException("Deposit date is required");
        }
        if (amount != null && amount.signum() < 0) {
            throw new IllegalArgumentException("Challan amount cannot be negative");
        }
        TdsChallan challan = challanRepository.findFirstByFinancialYearAndDeductionYearAndDeductionMonthAndActiveTrue(fy,
                deductionMonth.getYear(), deductionMonth.getMonthValue()).orElseGet(() -> {
                    TdsChallan created = new TdsChallan();
                    created.setFinancialYear(fy);
                    created.setDeductionYear(deductionMonth.getYear());
                    created.setDeductionMonth(deductionMonth.getMonthValue());
                    created.setCreatedBy(actor);
                    return created;
                });
        challan.setBsrCode(bsr);
        challan.setChallanSerial(serial);
        challan.setDepositDate(depositDate);
        challan.setChallanAmount(amount);
        challan.setRemarks(remarks == null || remarks.isBlank() ? null : remarks.trim());
        challan.setUpdatedBy(actor);
        return challanRepository.save(challan);
    }

    public void deleteChallan(Long id, String actor) {
        TdsChallan challan = challanRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Challan not found"));
        challan.setActive(false);
        challan.setUpdatedBy(actor);
        challanRepository.save(challan);
    }

    public TdsQuarterReturn saveReceipt(String financialYear, int quarter, String receiptNumber, String actor) {
        String fy = IncomeTaxService.requireFinancialYear(financialYear);
        if (quarter < 1 || quarter > 4) {
            throw new IllegalArgumentException("Quarter must be 1 to 4");
        }
        String receipt = receiptNumber == null ? "" : receiptNumber.trim();
        if (receipt.isEmpty() || receipt.length() > 30) {
            throw new IllegalArgumentException("Receipt number is required (up to 30 characters)");
        }
        TdsQuarterReturn row = quarterRepository.findFirstByFinancialYearAndQuarter(fy, quarter).orElseGet(() -> {
            TdsQuarterReturn created = new TdsQuarterReturn();
            created.setFinancialYear(fy);
            created.setQuarter(quarter);
            created.setCreatedBy(actor);
            return created;
        });
        row.setReceiptNumber(receipt);
        row.setActive(true);
        row.setUpdatedBy(actor);
        return quarterRepository.save(row);
    }
}
