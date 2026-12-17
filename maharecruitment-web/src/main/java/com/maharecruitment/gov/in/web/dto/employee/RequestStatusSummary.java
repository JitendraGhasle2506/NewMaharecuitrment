package com.maharecruitment.gov.in.web.dto.employee;

import java.time.LocalDate;
import java.util.List;

/** Compact leave / tour status shown on the employee dashboard. */
public record RequestStatusSummary(int total, int pending, int approved, int rejected, List<Item> recent) {

    public static final RequestStatusSummary EMPTY = new RequestStatusSummary(0, 0, 0, 0, List.of());

    /** One recent application; status is normalised to PENDING / APPROVED / REJECTED / CANCELLED. */
    public record Item(String title, LocalDate startDate, LocalDate endDate, String status) {

        public long days() {
            if (startDate == null || endDate == null) {
                return 1;
            }
            return java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate) + 1;
        }
    }

    public static String normalise(String status) {
        String value = status == null ? "" : status.trim().toUpperCase();
        return "ACCEPTED".equals(value) ? "APPROVED" : value;
    }
}
