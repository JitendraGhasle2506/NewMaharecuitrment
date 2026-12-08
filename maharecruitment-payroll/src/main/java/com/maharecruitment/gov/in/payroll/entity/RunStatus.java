package com.maharecruitment.gov.in.payroll.entity;

/** CANCELLED is an approved or locked bill withdrawn through the cancellation workflow; it never counts as payroll. */
public enum RunStatus {
    DRAFT, VERIFIED, APPROVED, LOCKED, CANCELLED
}
