package com.maharecruitment.gov.in.invoice.proforma;

/** What one auditor level may do: its proforma invoice step and whether it may generate tax invoices. */
public record LevelSetting(ProformaStage stage, boolean taxInvoice) {
}
