package com.maharecruitment.gov.in.invoice.proforma;

import java.math.BigDecimal;

public record ProformaInvoiceRecord(Long id, String piNumber, ProformaStatus status, String generatedBy,
        BigDecimal totalAmount, String lastRemark, String snapshot, Long taxInvoiceId,
        boolean taxInvoiceInactive) {

    public ProformaInvoiceRecord(long id, String piNumber, ProformaStatus status, String generatedBy,
            BigDecimal totalAmount, String lastRemark, String snapshot, Long taxInvoiceId) {
        this(id, piNumber, status, generatedBy, totalAmount, lastRemark, snapshot, taxInvoiceId, false);
    }
    public boolean hasActiveTaxInvoice() {
        return taxInvoiceId != null && !taxInvoiceInactive;
    }
}
