package com.maharecruitment.gov.in.invoice.proforma;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Base64;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.FontFactory;
import com.itextpdf.text.Image;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfPageEventHelper;
import com.itextpdf.text.pdf.PdfTemplate;
import com.itextpdf.text.pdf.PdfWriter;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceLineItemView;
import com.maharecruitment.gov.in.invoice.dto.TaxInvoiceView;

/**
 * Renders a proforma invoice as an A4 PDF. The company header and the registered address / CIN footer are drawn on
 * every page, with the invoice content between them.
 */
public final class ProformaPdfWriter {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 8);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
    private static final Font SMALL_BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7);
    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13);
    private static final float HEADER_HEIGHT = 74f;
    private static final float FOOTER_HEIGHT = 40f;

    private ProformaPdfWriter() {
    }

    static byte[] write(TaxInvoiceView invoice, String piNumber) {
        return write(invoice, "PROFORMA INVOICE", "PI No.", piNumber);
    }

    public static byte[] writeTaxInvoice(TaxInvoiceView invoice) {
        return write(invoice, "TAX INVOICE", "TI No.", invoice.getTiNumber());
    }

    private static byte[] write(TaxInvoiceView invoice, String title, String numberLabel, String number) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 24, 24, 24 + HEADER_HEIGHT, 20 + FOOTER_HEIGHT);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new Frame(invoice));
            document.open();
            document.add(centered(invoice.getDocumentTitle() == null ? title : invoice.getDocumentTitle(), TITLE, 4));
            document.add(meta(invoice, numberLabel, number));
            document.add(items(invoice, rupeeSymbol(writer)));
            document.add(payment(invoice));
            document.add(terms());
            document.add(signatures(invoice));
            document.close();
        } catch (DocumentException | IOException ex) {
            throw new IllegalStateException("Could not create the invoice PDF.", ex);
        }
        return out.toByteArray();
    }

    private static Paragraph centered(String text, Font font, float after) {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setAlignment(Element.ALIGN_CENTER);
        paragraph.setSpacingAfter(after);
        return paragraph;
    }

    private static PdfPCell cell(Phrase phrase, int border, int align) {
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(border);
        cell.setHorizontalAlignment(align);
        cell.setPadding(3);
        return cell;
    }

    private static PdfPCell cell(String text, Font font, int align) {
        return cell(new Phrase(text == null ? "" : text, font), Rectangle.BOX, align);
    }

    private static String branch(TaxInvoiceView invoice) {
        String bank = invoice.getBankName();
        String branch = invoice.getBranchName();
        if (bank != null && !bank.isBlank() && branch != null && !branch.isBlank()) {
            return bank + ", " + branch;
        }
        return value(branch != null && !branch.isBlank() ? branch : bank);
    }

    private static String value(String text) {
        return text == null || text.isBlank() ? "-" : text;
    }

    private static PdfPTable meta(TaxInvoiceView invoice, String numberLabel, String number) throws DocumentException {
        PdfPTable details = new PdfPTable(new float[] {34, 3, 63});
        details.setWidthPercentage(100);
        String[][] rows = {
                {"Date", invoice.getTiDate() == null ? "-" : DATE.format(invoice.getTiDate())},
                {"Client/ Dept GSTIN", invoice.isClientGstinAvailable() ? "Yes" : "No"},
                {"Client TAN", value(invoice.getClientTan())},
                {"Client GST Number", value(invoice.getClientGstNumber())},
                {"Place Of Supply", value(invoice.getPlaceOfSupply())},
                {"Dept Ref/ WO No.", value(invoice.getDeptRefNumber())},
                {"Dept Ref/ WO Date", invoice.getDeptRefDate() == null ? "-" : DATE.format(invoice.getDeptRefDate())},
                {"PM Name", value(invoice.getPmName())},
                {"Project Name", value(invoice.getProjectName())}};
        for (String[] row : rows) {
            details.addCell(cell(new Phrase(row[0], BOLD), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
            details.addCell(cell(new Phrase(":", NORMAL), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
            details.addCell(cell(new Phrase(row[1], NORMAL), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
        }
        PdfPTable left = new PdfPTable(1);
        left.setWidthPercentage(100);
        left.addCell(cell(new Phrase(numberLabel + ": " + number, BOLD), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
        Phrase recipient = new Phrase("\nTo,\n", NORMAL);
        recipient.add(new Chunk(value(invoice.getBilledTo()) + "\n", BOLD));
        recipient.add(new Chunk(invoice.getBillingAddress() == null ? "" : invoice.getBillingAddress(), NORMAL));
        left.addCell(cell(recipient, Rectangle.NO_BORDER, Element.ALIGN_LEFT));

        PdfPTable table = new PdfPTable(new float[] {48, 52});
        table.setWidthPercentage(100);
        table.setSpacingAfter(4);
        PdfPCell leftCell = new PdfPCell(left);
        leftCell.setPadding(0);
        PdfPCell rightCell = new PdfPCell(details);
        rightCell.setPadding(2);
        table.addCell(leftCell);
        table.addCell(rightCell);
        return table;
    }

    // Helvetica has no rupee glyph. Reuse one vector symbol per document, independent of host fonts.
    private static Image rupeeSymbol(PdfWriter writer) throws DocumentException {
        PdfTemplate symbol = writer.getDirectContent().createTemplate(5, 6);
        symbol.setLineWidth(.65f);
        symbol.moveTo(.3, 5.6);
        symbol.lineTo(4.7, 5.6);
        symbol.moveTo(.3, 4.25);
        symbol.lineTo(4.7, 4.25);
        symbol.moveTo(1.4, 5.6);
        symbol.curveTo(4.1, 5.6, 4.1, 2.8, 1.4, 2.8);
        symbol.lineTo(.8, 2.8);
        symbol.lineTo(3.7, .25);
        symbol.stroke();
        Image image = Image.getInstance(symbol);
        image.setAlt("\u20B9");
        return image;
    }

    private static PdfPCell money(Image rupee, String amount, Font font) {
        Phrase text = new Phrase();
        if (amount != null && !amount.isBlank()) {
            text.add(new Chunk(rupee, 0, 0));
            text.add(new Chunk(" " + amount, font));
        }
        return cell(text, Rectangle.BOX, Element.ALIGN_RIGHT);
    }

    private static PdfPTable items(TaxInvoiceView invoice, Image rupee) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[] {5, 21, 13, 18, 9, 6, 13, 15});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSpacingAfter(4);
        for (String head : new String[] {"Sr No.", "Description", "GR Rate", "Required Period", "SAC/HSN", "Qty",
                "Rate", "Total Amount"}) {
            PdfPCell cell = cell(head, BOLD, Element.ALIGN_CENTER);
            cell.setBackgroundColor(new BaseColor(238, 242, 247));
            table.addCell(cell);
        }
        List<TaxInvoiceLineItemView> lines = invoice.getDesignationLines();
        int number = 1;
        for (TaxInvoiceLineItemView line : lines) {
            table.addCell(cell(String.valueOf(number++), NORMAL, Element.ALIGN_CENTER));
            table.addCell(cell(value(line.getDescription()), NORMAL, Element.ALIGN_LEFT));
            table.addCell(money(rupee, line.getGrossRateDisplay(), NORMAL));
            table.addCell(cell(line.getRequiredPeriodDisplay(), NORMAL, Element.ALIGN_CENTER));
            table.addCell(cell(line.getSacHsn(), NORMAL, Element.ALIGN_CENTER));
            table.addCell(cell(line.getQuantity() + ".00", NORMAL, Element.ALIGN_CENTER));
            table.addCell(money(rupee, line.getRatePerMonthDisplay(), NORMAL));
            table.addCell(money(rupee, line.getTotalAmountDisplay(), NORMAL));
        }
        summary(table, rupee, "BASIC Amount", invoice.getBaseAmountDisplay());
        if (invoice.getIgstRate() != null) {
            summary(table, rupee, "IGST @ " + invoice.getIgstRateDisplay() + "%", invoice.getIgstAmountDisplay());
        } else {
            summary(table, rupee, "SGST @ " + invoice.getSgstRateDisplay() + "%", invoice.getSgstAmountDisplay());
            summary(table, rupee, "CGST @ " + invoice.getCgstRateDisplay() + "%", invoice.getCgstAmountDisplay());
        }
        PdfPCell words = cell("Total (In words): " + invoice.getAmountInWords(), BOLD, Element.ALIGN_LEFT);
        words.setColspan(7);
        table.addCell(words);
        table.addCell(money(rupee, invoice.getTotalAmountDisplay(), BOLD));
        return table;
    }

    private static void summary(PdfPTable table, Image rupee, String label, String amount) {
        PdfPCell labelCell = cell(label, BOLD, Element.ALIGN_RIGHT);
        labelCell.setColspan(7);
        table.addCell(labelCell);
        table.addCell(money(rupee, amount, BOLD));
    }

    private static PdfPTable payment(TaxInvoiceView invoice) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[] {65, 35});
        table.setWidthPercentage(100);
        table.setSpacingAfter(4);
        table.setKeepTogether(true);
        Phrase bank = new Phrase("Bank Account Details for Payment\n", BOLD);
        bank.add(new Chunk("Name: " + value(invoice.getAccountHolderName())
                + "\nBranch Name: " + branch(invoice) + "\nAccount No.: "
                + value(invoice.getAccountNumber()) + "\nIFSC: " + value(invoice.getIfscCode()), NORMAL));
        Phrase company = new Phrase("Company Details\n", BOLD);
        company.add(new Chunk("PAN: " + value(invoice.getPanNumber()) + "\nGST No.: " + value(invoice.getGstNumber()),
                NORMAL));
        table.addCell(cell(bank, Rectangle.BOX, Element.ALIGN_LEFT));
        table.addCell(cell(company, Rectangle.BOX, Element.ALIGN_LEFT));
        return table;
    }

    private static PdfPTable terms() throws DocumentException {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(4);
        table.setKeepTogether(true);
        table.addCell(cell("Terms & Conditions", BOLD, Element.ALIGN_CENTER));
        String[] terms = {
                "Any changes or amendment required in the Invoice should be brought to our notice within 8 days from "
                        + "date of this Invoice. (Like Name & Address of Department, missing/wrong GSTIN number of "
                        + "Customer, service period, etc).",
                "RTGS details by e-mail or letter to MAHAIT office.(mahaitaccounts@mahait.org).",
                "Interest will be applicable, If the payment is not received within 15 working days.",
                "Any deduction from an invoice like TDS has to be deposited in the Govt treasury otherwise it will "
                        + "be treated as out standing from the department, kindly deduct 2% as income tax TDS and "
                        + "deposit the same.",
                "If the customer or department did not share the GSTIN then it is considered as B2C sales.",
                "All disputes subject to Mumbai Jurisdiction."};
        PdfPCell body = new PdfPCell();
        body.setPadding(6);
        com.itextpdf.text.List numbered = new com.itextpdf.text.List(true, 13f);
        for (String term : terms) {
            com.itextpdf.text.ListItem item = new com.itextpdf.text.ListItem(term, NORMAL);
            item.setLeading(10f);
            item.setSpacingAfter(2f);
            item.setAlignment(Element.ALIGN_LEFT);
            numbered.add(item);
        }
        body.addElement(numbered);
        table.addCell(body);
        return table;
    }

    private static PdfPTable signatures(TaxInvoiceView invoice) throws DocumentException, IOException {
        PdfPTable table = new PdfPTable(new float[] {38, 24, 38});
        table.setWidthPercentage(100);
        table.setKeepTogether(true);
        PdfPCell customer = cell("Customer's Seal and Signature", BOLD, Element.ALIGN_CENTER);
        customer.setMinimumHeight(108);
        customer.setPaddingBottom(7);
        customer.setVerticalAlignment(Element.ALIGN_BOTTOM);
        PdfPCell qr = cell("", NORMAL, Element.ALIGN_CENTER);
        qr.setVerticalAlignment(Element.ALIGN_MIDDLE);
        String dataUrl = invoice.getQrCodeDataUrl();
        String prefix = "data:image/png;base64,";
        if (dataUrl != null && dataUrl.startsWith(prefix)) {
            Image image = Image.getInstance(Base64.getDecoder().decode(dataUrl.substring(prefix.length())));
            image.scaleToFit(48, 48);
            image.setAlignment(Element.ALIGN_CENTER);
            qr.addElement(image);
        }
        PdfPCell company = cell("Authorised Signatory\n" + value(invoice.getCompanyName()), BOLD, Element.ALIGN_CENTER);
        company.setPaddingBottom(7);
        company.setVerticalAlignment(Element.ALIGN_BOTTOM);
        table.addCell(customer);
        table.addCell(qr);
        table.addCell(company);
        return table;
    }

    /** Draws the company header and the registered address / CIN footer on every page. */
    private static final class Frame extends PdfPageEventHelper {

        private final TaxInvoiceView invoice;
        private Image logo;

        Frame(TaxInvoiceView invoice) {
            this.invoice = invoice;
            try (InputStream in = ProformaPdfWriter.class.getResourceAsStream("/static/img/mahait_logo.png")) {
                if (in != null) {
                    logo = Image.getInstance(in.readAllBytes());
                    logo.scaleToFit(52, 52);
                }
            } catch (Exception ex) {
                logo = null;
            }
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            try {
                float left = document.left();
                float right = document.right();
                float top = document.getPageSize().getHeight() - 22;
                if (logo != null) {
                    logo.setAbsolutePosition(left, top - 54);
                    writer.getDirectContent().addImage(logo);
                }
                Phrase heading = new Phrase("Maharashtra Information Technology Corporation Limited.",
                        FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13));
                float textLeft = left + 62;
                float centerX = (textLeft + right) / 2;
                ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER, heading, centerX, top - 14,
                        0);
                ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER,
                        new Phrase("(A Government of Maharashtra Enterprise)", NORMAL), centerX, top - 27, 0);
                var canvas = writer.getDirectContent();
                canvas.setLineWidth(0.5f);
                canvas.moveTo(textLeft, top - 34);
                canvas.lineTo(right, top - 34);
                canvas.moveTo(textLeft, top - 52);
                canvas.lineTo(right, top - 52);
                canvas.stroke();
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("Office Address : 3rd Floor, Apeejay House, Dinshaw Vacha Road, Near K. C. College, "
                                + "Churchgate, Mumbai - 400020.", SMALL_BOLD), centerX, top - 46, 0);
                float base = 20 + 14;
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("Registered Address : 5th Floor, Room No. 514, Annex Building, Madame Cama Road, "
                                + "Mantralaya, Mumbai City, Maharashtra - 400 032.", SMALL_BOLD),
                        (left + right) / 2, base + 10, 0);
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("Tel : 022 4512 1900  |  E-mail : info.mahait@mahait.org  |  Website : www.mahait.org",
                                SMALL_BOLD), (left + right) / 2, base - 10, 0);
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("CIN : " + value(invoice.getCinNumber()) + "  |  GSTIN : "
                                + value(invoice.getGstNumber()), SMALL_BOLD), (left + right) / 2, base, 0);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
