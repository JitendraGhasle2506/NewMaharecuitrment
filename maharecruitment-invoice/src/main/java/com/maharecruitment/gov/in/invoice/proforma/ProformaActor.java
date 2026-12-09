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

    public boolean canGenerateTaxInvoice() {
        return taxInvoice;
    }

    public boolean canConfigure() {
        return level == SETTINGS_LEVEL;
    }

    public String roleLabel() {
        return stage.getRoleLabel();
    }
}
