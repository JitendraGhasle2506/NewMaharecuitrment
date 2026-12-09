package com.maharecruitment.gov.in.invoice.proforma;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.Test;

class ProformaCsvWriterTest {

    @Test
    void writesHeaderAndQuotedRowsAndDefusesFormulas() {
        ProformaInvoiceListItem item = new ProformaInvoiceListItem(1L, "PI-1226-00001", LocalDate.of(2026, 12, 8),
                "=Project, \"X\"", "Dept", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8),
                new BigDecimal("1180.50"), ProformaStatus.APPROVED, "gen@x.org", LocalDateTime.of(2026, 12, 8, 18, 0),
                null);
        String csv = new String(ProformaCsvWriter.write(List.of(item)), StandardCharsets.UTF_8);
        assertThat(csv).startsWith("﻿PI No.,PI Date").contains("\"PI-1226-00001\"", "\"08/12/2026\"",
                "\"'=Project, \"\"X\"\"\"", "\"1180.50\"", "\"08/12/2026 18:00\"");
    }

    @Test
    void monthReplacesTheDateRangeAndReversedRangesAreOrdered() {
        ProformaInvoiceFilter month = ProformaInvoiceFilter.of(null, YearMonth.of(2026, 2), LocalDate.of(2026, 1, 1),
                null, "  ");
        assertThat(month.fromDate()).isEqualTo(LocalDate.of(2026, 2, 1));
        assertThat(month.toDate()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(month.search()).isNull();
        ProformaInvoiceFilter reversed = ProformaInvoiceFilter.of(null, null, LocalDate.of(2026, 5, 9),
                LocalDate.of(2026, 5, 1), "abc ");
        assertThat(reversed.fromDate()).isEqualTo(LocalDate.of(2026, 5, 1));
        assertThat(reversed.search()).isEqualTo("abc");
    }
}
