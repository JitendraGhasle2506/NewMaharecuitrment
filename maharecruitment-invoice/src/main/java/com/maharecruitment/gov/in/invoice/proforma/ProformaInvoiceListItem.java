package com.maharecruitment.gov.in.invoice.proforma;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.maharecruitment.gov.in.invoice.dto.IndianAmount;

public record ProformaInvoiceListItem(Long id, String piNumber, LocalDate piDate, String projectName, String billedTo,
        LocalDate periodStart, LocalDate periodEnd, BigDecimal totalAmount, ProformaStatus status,
        String generatedBy, LocalDateTime generatedOn, String lastRemark) {
    public String formattedTotal() {
        return IndianAmount.format(totalAmount);
    }
}
