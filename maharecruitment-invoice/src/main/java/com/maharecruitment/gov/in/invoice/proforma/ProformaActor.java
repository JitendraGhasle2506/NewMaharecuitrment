package com.maharecruitment.gov.in.invoice.proforma;

/**
 * The signed-in auditor, their level and what that level is currently allowed to do. Level 1 is the highest and is
 * always the approver who maintains the level settings.
 */
public record ProformaActor(String loginId, int level, ProformaStage stage, boolean taxInvoice) {

    public static final int SETTINGS_LEVEL = 1;

    public ProformaActor(String loginId, int level, ProformaStage stage) {
        this(loginId, level, stage, true);
    }

    public boolean canGenerate() {
        return stage == ProformaStage.GENERATE;
    }

    public boolean canReview() {
        return stage == ProformaStage.REVIEW;
    }

    public boolean canApprove() {
        return stage == ProformaStage.APPROVE;
    }

    /** Only the generating levels (3 to 5 by default) create tax invoices, and only if Level 1 left it enabled. */
    public boolean canGenerateTaxInvoice() {
        return taxInvoice && stage == ProformaStage.GENERATE;
    }

    public boolean canConfigure() {
        return level == SETTINGS_LEVEL;
    }

    public String roleLabel() {
        return stage.getRoleLabel();
    }
}
