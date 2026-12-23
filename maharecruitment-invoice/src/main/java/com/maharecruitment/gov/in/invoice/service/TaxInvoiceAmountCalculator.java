package com.maharecruitment.gov.in.invoice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import com.maharecruitment.gov.in.department.entity.DepartmentTaxRateMasterEntity;

import org.springframework.stereotype.Component;

import com.maharecruitment.gov.in.invoice.service.model.TaxInvoiceAmountBreakdown;

@Component
public class TaxInvoiceAmountCalculator {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    public BigDecimal totalGstRate(List<DepartmentTaxRateMasterEntity> rates) {
        return componentRate(rates, "CGST").add(componentRate(rates, "SGST"));
    }

    public TaxInvoiceAmountBreakdown calculateGst(BigDecimal baseAmount, String gstin,
            List<DepartmentTaxRateMasterEntity> rates) {
        BigDecimal cgstRate = componentRate(rates, "CGST");
        BigDecimal sgstRate = componentRate(rates, "SGST");
        return applyGst(baseAmount, gstin, cgstRate, sgstRate);
    }

    public TaxInvoiceAmountBreakdown calculateGrGst(BigDecimal baseAmount, String gstin, BigDecimal totalPercentage) {
        BigDecimal half = totalPercentage.divide(BigDecimal.valueOf(2));
        return applyGst(baseAmount, gstin, half, half);
    }

    private TaxInvoiceAmountBreakdown applyGst(BigDecimal baseAmount, String gstin,
            BigDecimal cgstRate, BigDecimal sgstRate) {
        String number = gstin == null ? "" : gstin.trim();
        if (number.matches("[0-9]{2}.*") && !number.startsWith("27")) {
            return calculate(baseAmount, BigDecimal.ZERO, BigDecimal.ZERO, cgstRate.add(sgstRate));
        }
        return calculate(baseAmount, cgstRate, sgstRate);
    }

    private BigDecimal componentRate(List<DepartmentTaxRateMasterEntity> rates, String code) {
        return rates.stream().filter(rate -> code.equalsIgnoreCase(rate.getTaxCode()))
                .map(DepartmentTaxRateMasterEntity::getRatePercentage)
                .findFirst().orElse(new BigDecimal("9.0000"));
    }

    public TaxInvoiceAmountBreakdown calculate(BigDecimal baseAmount, BigDecimal cgstRate, BigDecimal sgstRate) {
        return calculate(baseAmount, cgstRate, sgstRate, null);
    }

    private TaxInvoiceAmountBreakdown calculate(BigDecimal baseAmount, BigDecimal cgstRate, BigDecimal sgstRate,
            BigDecimal igstRate) {
        BigDecimal normalizedBaseAmount = normalizeCurrency(baseAmount);
        BigDecimal normalizedCgstRate = normalizeRate(cgstRate);
        BigDecimal normalizedSgstRate = normalizeRate(sgstRate);

        BigDecimal cgstAmount = calculateTaxAmount(normalizedBaseAmount, normalizedCgstRate);
        BigDecimal sgstAmount = calculateTaxAmount(normalizedBaseAmount, normalizedSgstRate);
        BigDecimal normalizedIgstRate = igstRate == null ? null : normalizeRate(igstRate);
        BigDecimal igstAmount = normalizedIgstRate == null ? null
                : calculateTaxAmount(normalizedBaseAmount, normalizedIgstRate);
        BigDecimal taxAmount = igstAmount == null ? cgstAmount.add(sgstAmount) : igstAmount;
        BigDecimal totalAmount = normalizedBaseAmount.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        return new TaxInvoiceAmountBreakdown(
                normalizedBaseAmount,
                normalizedCgstRate,
                cgstAmount,
                normalizedSgstRate,
                sgstAmount,
                normalizedIgstRate,
                igstAmount,
                taxAmount,
                totalAmount);
    }

    private BigDecimal calculateTaxAmount(BigDecimal baseAmount, BigDecimal ratePercentage) {
        if (baseAmount.compareTo(ZERO) <= 0 || ratePercentage.compareTo(ZERO) <= 0) {
            return ZERO;
        }
        return baseAmount.multiply(ratePercentage)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalizeCurrency(BigDecimal value) {
        if (value == null) {
            return ZERO;
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalizeRate(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }
}
