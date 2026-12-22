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
    void createsAMultiPagePdfWithTheInvoiceContent() throws java.io.IOException {
        TaxInvoiceView invoice = TaxInvoiceView.builder().tiNumber("EMP-1").tiDate(LocalDate.of(2026, 12, 8))
                .deptRefDate(LocalDate.of(2026, 12, 1)).deptRefNumber("\u0915\u094d\u0930\u092e\u093e\u0902\u0915/123")
                .placeOfSupply("Maharashtra").billedTo("Department")
                .clientTan("ABCD12345E").billingAddress("Address").baseAmountDisplay("1,000.00").totalAmountDisplay("1,180.00")
                .sgstRateDisplay("9.0000").sgstAmountDisplay("90.00").cgstRateDisplay("9").cgstAmountDisplay("90.00")
                .amountInWords("One Thousand Rupees Only").companyName("MahaIT").panNumber("ABCDE1545T")
                .gstNumber("27ABCDE1545TK1Z7").build();
        invoice.setProjectName("Project");
        invoice.setLineItems(java.util.stream.IntStream.range(0, 60).mapToObj(i -> TaxInvoiceLineItemView.builder()
                .description("Dev " + i).designationName("Dev " + i).levelCode("L1").quantity(1)
                .totalAmount(new BigDecimal("1000")).ratePerMonth(new BigDecimal("1000"))
                .requiredPeriodDisplay("01-12-2026 to 08-12-2026").ratePerMonthDisplay("1,000.00")
                .totalAmountDisplay("1,000.00").employeeId((long) i).sacHsn("998313").build()).toList());
        byte[] pdf = ProformaPdfWriter.write(invoice, "PI-1226-00001");
        com.itextpdf.text.pdf.PdfReader tax = new com.itextpdf.text.pdf.PdfReader(ProformaPdfWriter.writeTaxInvoice(invoice));
        assertThat(com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(tax, 1))
                .contains("Client TAN", "TI No.").doesNotContain("Rate/Month");
        tax.close();
        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        com.itextpdf.text.pdf.PdfReader reader;
        try {
            reader = new com.itextpdf.text.pdf.PdfReader(pdf);
        } catch (java.io.IOException ex) {
            throw new AssertionError(ex);
        }
        assertThat(reader.getNumberOfPages()).isGreaterThan(1);
        StringBuilder text = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            text.append(com.itextpdf.text.pdf.parser.PdfTextExtractor.getTextFromPage(reader, page));
        }
        reader.close();
        assertThat(text.toString()).contains("SGST @ 9.0%", "Authorized Signatory", "Terms & Conditions",
                "Rate/Month", "PROFORMA INVOICE", "Indian Rupee One Thousand Only", "/123", "Dev 59")
                .doesNotContain("Client TAN", "ABCD12345E", "Rs.", "9.0000%");
    }
}
