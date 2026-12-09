package com.maharecruitment.gov.in.invoice.proforma;

/** An active auditor user and the level assigned to them (null when not assigned yet). */
public record AuditorUserView(long id, String name, String email, Integer level) {
}
