package com.maharecruitment.gov.in.invoice.proforma;

import java.math.BigDecimal;

public record ProformaInvoiceRecord(Long id, String piNumber, ProformaStatus status, String generatedBy,
        BigDecimal totalAmount, String lastRemark, String snapshot, Long taxInvoiceId) {
}
