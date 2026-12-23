package com.maharecruitment.gov.in.invoice.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TaxInvoiceView {

    @Builder.Default
    private String documentTitle = "PROFORMA INVOICE";

    // Keep the original GST percentage through preview and submission.
    private BigDecimal grGstPercentage;
    private Long departmentTaxInvoiceId;
    private Long departmentProjectApplicationId;
    private Long departmentRegistrationId;
    private String requestId;
    private String deptRefNumber;
    private LocalDate tiDate;
    private LocalDate deptRefDate;
    private String tiNumber;
    private String projectName;
    private String projectCode;
    private String pmName;
    private String billedTo;
    private String billingAddress;
    private boolean clientGstinAvailable;
    private String clientGstNumber;
    private String clientTan;
    private String placeOfSupply;
    private BigDecimal baseAmount;
    private BigDecimal agencyCommissionAmount;
    private BigDecimal mahaItCommissionAmount;
    private String agencyCommissionAmountDisplay;
    private String mahaItCommissionAmountDisplay;
    private BigDecimal cgstRate;
    private BigDecimal cgstAmount;
    private BigDecimal sgstRate;
    private BigDecimal sgstAmount;
    private BigDecimal igstRate;
    private BigDecimal igstAmount;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String companyName;
    private String companyAddress;
    private String cinNumber;
    private String panNumber;
    private String gstNumber;
    private String bankName;
    private String branchName;
    private String accountHolderName;
    private String accountNumber;
    private String ifscCode;
    private String amountInWords;
    private String baseAmountDisplay;
    private String cgstRateDisplay;
    private String cgstAmountDisplay;
    private String sgstRateDisplay;
    private String sgstAmountDisplay;
    private String igstRateDisplay;
    private String igstAmountDisplay;
    private String taxAmountDisplay;
    private String totalAmountDisplay;
    private String legacySacHsn;
    private Integer legacyQuantityTotal;
    private String legacyDurationDisplay;
    private String legacyRatePerMonthTotalDisplay;
    private String legacyLineAmountTotalDisplay;
    private String qrCodeDataUrl;
    private Long generatedByUserId;
    private String generatedByName;
    private String generatedByLoginId;
    private LocalDateTime generatedOn;
    private Long lastUpdatedByUserId;
    private String lastUpdatedByName;
    private String lastUpdatedByLoginId;
    private LocalDateTime lastUpdatedOn;

    @Builder.Default
    private List<TaxInvoiceLineItemView> lineItems = new ArrayList<>();

    @Builder.Default
    private List<TaxInvoiceAuditEntryView> auditTrail = new ArrayList<>();

    // Older invoice snapshots store formatted rates with fixed decimal places.
    private static String compactRate(String display) {
        if (display == null || !display.contains(".")) {
            return display;
        }
        return display.replaceFirst("0+$", "").replaceFirst("\\.$", "");
    }

    public String displayRate(String rate, boolean proforma) {
        return proforma && rate != null && rate.matches("[0-9]+") ? rate + ".0" : rate;
    }

    public String displayWords(boolean proforma) {
        if (!proforma || amountInWords == null || amountInWords.isBlank() || amountInWords.startsWith("Indian Rupee")) {
            return amountInWords;
        }
        return "Indian Rupee " + amountInWords.replaceFirst(" Rupees? ", " ");
    }

    public String getCgstRateDisplay() {
        return compactRate(cgstRateDisplay);
    }

    public String getSgstRateDisplay() {
        return compactRate(sgstRateDisplay);
    }

    public String getIgstRateDisplay() {
        return compactRate(igstRateDisplay);
    }

    /**
     * Employee-wise invoices: one row per designation (same level, period and rate) with the employee count
     * as quantity. Display only; the per-employee {@link #lineItems} are what get saved.
     */
    @JsonIgnore
    public List<TaxInvoiceLineItemView> getDesignationLines() {
        Map<String, TaxInvoiceLineItemView> grouped = new LinkedHashMap<>();
        for (TaxInvoiceLineItemView item : lineItems) {
            String designation = item.getDesignationName() != null ? item.getDesignationName() : item.getDescription();
            String key = designation + "|" + item.getLevelCode() + "|" + item.getRequiredPeriodDisplay()
                    + "|" + item.getRatePerMonth();
            TaxInvoiceLineItemView row = grouped.get(key);
            if (row == null) {
                grouped.put(key, TaxInvoiceLineItemView.builder()
                        .description(designation)
                        .requiredPeriodDisplay(item.getRequiredPeriodDisplay() == null ? null
                                : item.getRequiredPeriodDisplay().replace('-', '/'))
                        .grossRateDisplay(IndianAmount.format(item.getRatePerMonth()).replaceFirst("\\.00$", ""))
                        .sacHsn(item.getSacHsn())
                        .quantity(1)
                        .ratePerMonth(item.getRatePerMonth())
                        .ratePerMonthDisplay(item.getRatePerMonthDisplay())
                        .totalAmount(item.getTotalAmount())
                        .build());
            } else {
                row.setQuantity(row.getQuantity() + 1);
                row.setTotalAmount(row.getTotalAmount().add(item.getTotalAmount()));
            }
        }
        List<TaxInvoiceLineItemView> rows = new ArrayList<>(grouped.values());
        for (TaxInvoiceLineItemView row : rows) {
            row.setTotalAmountDisplay(IndianAmount.format(row.getTotalAmount()));
            // Rate/Month is what is actually billed per head for the period (differs from the gross rate when part-month).
            row.setRatePerMonthDisplay(IndianAmount.format(row.getTotalAmount()
                    .divide(java.math.BigDecimal.valueOf(Math.max(1, row.getQuantity())), 2,
                            java.math.RoundingMode.HALF_UP)));
        }
        return rows;
    }
}
