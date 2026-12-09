package com.maharecruitment.gov.in.invoice.proforma;

import java.time.LocalDate;
import java.time.YearMonth;

/** Optional filters for the proforma invoice list and its download; dates are on the proforma invoice date. */
public record ProformaInvoiceFilter(ProformaStatus status, LocalDate fromDate, LocalDate toDate, String search) {

    public static final ProformaInvoiceFilter NONE = new ProformaInvoiceFilter(null, null, null, null);

    /** A month, when given, replaces the date range; a reversed range is put in order. */
    public static ProformaInvoiceFilter of(ProformaStatus status, YearMonth month, LocalDate from, LocalDate to,
            String search) {
        if (month != null) {
            from = month.atDay(1);
            to = month.atEndOfMonth();
        } else if (from != null && to != null && to.isBefore(from)) {
            LocalDate swap = from;
            from = to;
            to = swap;
        }
        String text = search == null ? null : search.trim();
        return new ProformaInvoiceFilter(status, from, to, text == null || text.isEmpty() ? null : text);
    }
}
