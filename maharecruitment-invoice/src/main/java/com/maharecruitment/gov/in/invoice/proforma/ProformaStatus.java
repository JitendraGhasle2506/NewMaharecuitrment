package com.maharecruitment.gov.in.invoice.proforma;

public enum ProformaStatus {
    PENDING_REVIEW("Available for review", "warning"),
    PENDING_APPROVAL("Available for approval", "info"),
    RETURNED("Returned for correction", "danger"),
    APPROVED("Approved", "success"),
    CANCELLED("Cancelled", "danger");

    private final String label;
    private final String badge;

    ProformaStatus(String label, String badge) {
        this.label = label;
        this.badge = badge;
    }

    public String getLabel() {
        return label;
    }

    public String getBadge() {
        return badge;
    }
}
