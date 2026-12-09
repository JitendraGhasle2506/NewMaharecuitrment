package com.maharecruitment.gov.in.invoice.proforma;

/** What an auditor level does in the proforma invoice workflow. */
public enum ProformaStage {
    GENERATE("Generate", "Generator"),
    REVIEW("Review", "Reviewer"),
    APPROVE("Approve", "Approver"),
    NONE("No access", "No access");

    private final String label;
    private final String roleLabel;

    ProformaStage(String label, String roleLabel) {
        this.label = label;
        this.roleLabel = roleLabel;
    }

    public String getLabel() {
        return label;
    }

    public String getRoleLabel() {
        return roleLabel;
    }
}
