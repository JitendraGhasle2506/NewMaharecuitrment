package com.maharecruitment.gov.in.invoice.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formats rupee amounts the Indian way: 12,34,567.89 (last three digits, then pairs). */
public final class IndianAmount {

    private IndianAmount() {
    }

    public static String format(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount.setScale(2, RoundingMode.HALF_UP);
        String plain = value.abs().toPlainString();
        int dot = plain.indexOf('.');
        String integer = dot < 0 ? plain : plain.substring(0, dot);
        String fraction = dot < 0 ? "00" : plain.substring(dot + 1);
        StringBuilder grouped = new StringBuilder();
        int head = integer.length() > 3 ? integer.length() - 3 : 0;
        for (int i = 0; i < head; i++) {
            if (i > 0 && (head - i) % 2 == 0) {
                grouped.append(',');
            }
            grouped.append(integer.charAt(i));
        }
        if (head > 0) {
            grouped.append(',');
        }
        grouped.append(integer.substring(head));
        return (value.signum() < 0 ? "-" : "") + grouped + "." + fraction;
    }
}
