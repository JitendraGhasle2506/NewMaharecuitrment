package com.maharecruitment.gov.in.invoice.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.department.entity.DepartmentTaxRateMasterEntity;
import com.maharecruitment.gov.in.department.repository.DepartmentTaxRateMasterRepository;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;
import com.maharecruitment.gov.in.invoice.service.model.TaxInvoiceAmountBreakdown;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InvoiceGstService {
    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    private static final List<String> COMPONENTS = List.of("CGST", "SGST");

    private final DepartmentTaxRateMasterRepository rates;
    private final TaxInvoiceAmountCalculator calculator;
    private final TaxInvoiceDisplayFormatter formatter;
    private final IndianCurrencyToWordsConverter words;

    public LocalDate today() {
        return LocalDate.now(INDIA);
    }

    public BigDecimal currentRate() {
        return calculator.totalGstRate(rates.findApplicableTaxRates(today()));
    }

    public record SavedRate(LocalDate start, String total) {}

    public List<SavedRate> savedRates() {
        var totals = new TreeMap<LocalDate, BigDecimal>(Comparator.reverseOrder());
        for (var rate : rates.findAll()) {
            if (Boolean.TRUE.equals(rate.getActive())
                    && COMPONENTS.stream().anyMatch(code -> code.equalsIgnoreCase(rate.getTaxCode()))) {
                totals.merge(rate.getEffectiveFrom(), rate.getRatePercentage(), BigDecimal::add);
            }
        }
        return totals.entrySet().stream()
                .map(entry -> new SavedRate(entry.getKey(), entry.getValue().stripTrailingZeros().toPlainString()))
                .toList();
    }

    @Transactional
    public void updateRate(BigDecimal totalRate, LocalDate effectiveFrom) {
        if (effectiveFrom == null) {
            throw new IllegalArgumentException("Choose an effective start date.");
        }
        if (totalRate == null || totalRate.signum() < 0 || totalRate.compareTo(BigDecimal.valueOf(100)) > 0
                || totalRate.stripTrailingZeros().scale() > 3) {
            throw new IllegalArgumentException("Enter a GST rate from 0 to 100 with up to three decimal places.");
        }
        rates.lockGstRates();
        List<DepartmentTaxRateMasterEntity> allRates = rates.findAll();
        BigDecimal componentRate = totalRate.divide(BigDecimal.TWO);
        for (String code : COMPONENTS) {
            List<DepartmentTaxRateMasterEntity> component = allRates.stream()
                    .filter(rate -> code.equalsIgnoreCase(rate.getTaxCode())).toList();
            LocalDate nextStart = component.stream()
                    .filter(rate -> Boolean.TRUE.equals(rate.getActive()) && rate.getEffectiveFrom().isAfter(effectiveFrom))
                    .map(DepartmentTaxRateMasterEntity::getEffectiveFrom)
                    .min(LocalDate::compareTo).orElse(null);
            for (DepartmentTaxRateMasterEntity rate : component) {
                if (Boolean.TRUE.equals(rate.getActive()) && rate.getEffectiveFrom().isBefore(effectiveFrom)
                        && (rate.getEffectiveTo() == null || !rate.getEffectiveTo().isBefore(effectiveFrom))) {
                    rate.setEffectiveTo(effectiveFrom.minusDays(1));
                }
            }
            DepartmentTaxRateMasterEntity rate = rates
                    .findFirstByTaxCodeIgnoreCaseAndEffectiveFromOrderByDepartmentTaxRateMasterIdAsc(code, effectiveFrom)
                    .orElseGet(DepartmentTaxRateMasterEntity::new);
            rate.setTaxCode(code);
            rate.setTaxName("CGST".equals(code) ? "Central Goods and Services Tax" : "State Goods and Services Tax");
            rate.setRatePercentage(componentRate);
            rate.setEffectiveFrom(effectiveFrom);
            rate.setEffectiveTo(nextStart == null ? null : nextStart.minusDays(1));
            rate.setActive(true);
            rates.save(rate);
        }
    }

    public void recalculate(TaxInvoiceView invoice) {
        TaxInvoiceAmountBreakdown gst = invoice.getGrGstPercentage() == null
                ? calculator.calculateGst(invoice.getBaseAmount(), invoice.getClientGstNumber(),
                        rates.findApplicableTaxRates(invoice.getTiDate()))
                : calculator.calculateGrGst(invoice.getBaseAmount(), invoice.getClientGstNumber(),
                        invoice.getGrGstPercentage());
        invoice.setCgstRate(gst.cgstRate());
        invoice.setCgstAmount(gst.cgstAmount());
        invoice.setCgstRateDisplay(formatter.formatRate(gst.cgstRate()));
        invoice.setCgstAmountDisplay(formatter.formatAmount(gst.cgstAmount()));
        invoice.setSgstRate(gst.sgstRate());
        invoice.setSgstAmount(gst.sgstAmount());
        invoice.setSgstRateDisplay(formatter.formatRate(gst.sgstRate()));
        invoice.setSgstAmountDisplay(formatter.formatAmount(gst.sgstAmount()));
        invoice.setIgstRate(gst.igstRate());
        invoice.setIgstAmount(gst.igstAmount());
        invoice.setIgstRateDisplay(gst.igstRate() == null ? null : formatter.formatRate(gst.igstRate()));
        invoice.setIgstAmountDisplay(gst.igstAmount() == null ? null : formatter.formatAmount(gst.igstAmount()));
        invoice.setTaxAmount(gst.taxAmount());
        invoice.setTaxAmountDisplay(formatter.formatAmount(gst.taxAmount()));
        invoice.setTotalAmount(gst.totalAmount());
        invoice.setTotalAmountDisplay(formatter.formatAmount(gst.totalAmount()));
        invoice.setAmountInWords(words.convert(gst.totalAmount()));
    }
}
