package com.maharecruitment.gov.in.invoice.proforma;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceLineItemView;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;

class ProformaPdfWriterTest {

    @Test
    void createsAMultiPagePdfWithTheInvoiceContent() {
        TaxInvoiceView invoice = TaxInvoiceView.builder().tiNumber("EMP-1").tiDate(LocalDate.of(2026, 12, 8))
                .deptRefDate(LocalDate.of(2026, 12, 1)).placeOfSupply("Maharashtra").billedTo("Department")
                .billingAddress("Address").baseAmountDisplay("1,000.00").totalAmountDisplay("1,180.00")
                .sgstRateDisplay("9").sgstAmountDisplay("90.00").cgstRateDisplay("9").cgstAmountDisplay("90.00")
                .amountInWords("One Thousand").companyName("MahaIT").panNumber("ABCDE1545T")
                .gstNumber("27ABCDE1545TK1Z7").build();
        invoice.setProjectName("Project");
        invoice.setLineItems(java.util.stream.IntStream.range(0, 60).mapToObj(i -> TaxInvoiceLineItemView.builder()
                .description("Dev " + i).designationName("Dev " + i).levelCode("L1").quantity(1)
                .totalAmount(new BigDecimal("1000")).ratePerMonth(new BigDecimal("1000"))
                .requiredPeriodDisplay("01-12-2026 to 08-12-2026").ratePerMonthDisplay("1,000.00")
                .totalAmountDisplay("1,000.00").employeeId((long) i).sacHsn("998313").build()).toList());
        byte[] pdf = ProformaPdfWriter.write(invoice, "PI-1226-00001");
        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        com.itextpdf.text.pdf.PdfReader reader;
        try {
            reader = new com.itextpdf.text.pdf.PdfReader(pdf);
        } catch (java.io.IOException ex) {
            throw new AssertionError(ex);
        }
        assertThat(reader.getNumberOfPages()).isGreaterThan(1);
    }
}
