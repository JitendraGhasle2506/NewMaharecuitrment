package com.maharecruitment.gov.in.invoice.proforma;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ProformaInvoiceListItem(Long id, String piNumber, LocalDate piDate, String projectName, String billedTo,
        LocalDate periodStart, LocalDate periodEnd, BigDecimal totalAmount, ProformaStatus status,
        String generatedBy, LocalDateTime generatedOn, String lastRemark) {
}
