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
    private final boolean pi;
    private final Font normal;
    private final Font bold;
    private final Font smallBold;
    private final Font titleFont;

    private ProformaPdfWriter(boolean pi) {
        this.pi = pi;
        String face = pi ? FontFactory.TIMES_BOLD : FontFactory.HELVETICA_BOLD;
        normal = FontFactory.getFont(pi ? FontFactory.TIMES_ROMAN : FontFactory.HELVETICA, 8);
        bold = FontFactory.getFont(face, 8);
        smallBold = FontFactory.getFont(face, 7);
        titleFont = FontFactory.getFont(face, pi ? 11 : 13);
    }

    static byte[] write(TaxInvoiceView invoice, String piNumber) {
        return new ProformaPdfWriter(true).render(invoice, "PROFORMA INVOICE", "PI No.", piNumber);
    }

    public static byte[] writeTaxInvoice(TaxInvoiceView invoice) {
        return new ProformaPdfWriter(false).render(invoice, "TAX INVOICE", "TI No.", invoice.getTiNumber());
    }

    private byte[] render(TaxInvoiceView invoice, String title, String numberLabel, String number) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = pi ? new Document(PageSize.A4, 39, 30, 101, 49)
                : new Document(PageSize.A4, 24, 24, 98, 60);
        try {
            PdfWriter writer = PdfWriter.getInstance(document, out);
            writer.setPageEvent(new Frame(invoice));
            document.open();
            document.add(centered(pi || invoice.getDocumentTitle() == null ? title : invoice.getDocumentTitle(),
                    titleFont, pi ? 10 : 4));
            document.add(meta(invoice, numberLabel, number, writer));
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

    private PdfPCell cell(Phrase phrase, int border, int align) {
        PdfPCell cell = new PdfPCell(phrase);
        cell.setBorder(border);
        cell.setHorizontalAlignment(align);
        cell.setPadding(pi ? 2 : 3);
        return cell;
    }

    private PdfPCell cell(String text, Font font, int align) {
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

    private PdfPTable meta(TaxInvoiceView invoice, String numberLabel, String number, PdfWriter writer) throws DocumentException {
        PdfPTable details = new PdfPTable(pi ? new float[] {29, 2, 69} : new float[] {34, 3, 63});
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
            if (pi) {
                if ("Client TAN".equals(row[0])) {
                    continue;
                }
                PdfPCell label = cell(row[0], bold, Element.ALIGN_LEFT);
                PdfPCell data = cell(fieldText(writer, ": " + ("-".equals(row[1]) ? "" : row[1])),
                        Rectangle.NO_BORDER, Element.ALIGN_LEFT);
                data.setColspan(2);
                for (PdfPCell field : new PdfPCell[] {label, data}) {
                    field.setBorder(Rectangle.NO_BORDER);
                    field.setPadding(0);
                    field.setLeading(10, 0);
                    details.addCell(field);
                }
                continue;
            }
            details.addCell(cell(new Phrase(row[0], bold), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
            details.addCell(cell(new Phrase(":", normal), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
            details.addCell(cell(new Phrase(row[1], normal), Rectangle.NO_BORDER, Element.ALIGN_LEFT));
        }
        PdfPTable left = new PdfPTable(1);
        left.setWidthPercentage(100);
        Phrase identifier = new Phrase(numberLabel + ": ", bold);
        identifier.add(new Chunk(number, pi ? normal : bold));
        PdfPCell id = cell(identifier, pi ? Rectangle.BOX : Rectangle.NO_BORDER, Element.ALIGN_LEFT);
        if (pi) {
            id.setPadding(4);
        }
        left.addCell(id);
        Phrase recipient = new Phrase(pi ? "To,\n" : "\nTo,\n", pi ? bold : normal);
        recipient.add(new Chunk(value(invoice.getBilledTo()) + "\n", bold));
        recipient.add(new Chunk(invoice.getBillingAddress() == null ? "" : invoice.getBillingAddress(), pi ? bold : normal));
        PdfPCell address = cell(recipient, pi ? Rectangle.BOX : Rectangle.NO_BORDER, Element.ALIGN_LEFT);
        if (pi) {
            address.setPadding(4);
        }
        left.addCell(address);

        PdfPTable table = new PdfPTable(pi ? new float[] {1, 1} : new float[] {48, 52});
        table.setWidthPercentage(100);
        table.setSpacingAfter(4);
        PdfPCell leftCell = new PdfPCell(left);
        if (pi) {
            // The number and recipient each own their border, including when the address wraps.
            leftCell.setBorder(Rectangle.NO_BORDER);
            left.setExtendLastRow(true);
        }
        leftCell.setPadding(0);
        PdfPCell rightCell = new PdfPCell(details);
        rightCell.setPadding(pi ? 4 : 2);
        table.addCell(leftCell);
        table.addCell(rightCell);
        return table;
    }

    // The built-in PDF fonts cannot shape Marathi work-order references. Keep Latin text
    // searchable and draw Devanagari runs with the host's Indic font and Java text layout.
    private Phrase fieldText(PdfWriter writer, String text) throws DocumentException {
        Phrase phrase = new Phrase();
        var runs = java.util.regex.Pattern.compile("\\p{InDevanagari}+|[^\\p{InDevanagari}]+").matcher(text);
        while (runs.find()) {
            String run = runs.group();
            if (run.charAt(0) < 0x900 || run.charAt(0) > 0x97f) {
                phrase.add(new Chunk(run, normal));
                continue;
            }
            java.awt.Font font = new java.awt.Font("Dialog", java.awt.Font.PLAIN, 8);
            for (String family : List.of("Nirmala UI", "Noto Sans Devanagari", "Mangal")) {
                if (font.canDisplayUpTo(run) == -1) {
                    break;
                }
                font = new java.awt.Font(family, java.awt.Font.PLAIN, 8);
            }
            var layout = new java.awt.font.TextLayout(run, font, new java.awt.font.FontRenderContext(null, true, true));
            float height = layout.getAscent() + layout.getDescent();
            PdfTemplate glyphs = writer.getDirectContent().createTemplate(layout.getAdvance(), height);
            var graphics = new com.itextpdf.awt.PdfGraphics2D(glyphs, layout.getAdvance(), height, true);
            try {
                layout.draw(graphics, 0, layout.getAscent());
            } finally {
                graphics.dispose();
            }
            Image image = Image.getInstance(glyphs);
            image.setAlt(run);
            phrase.add(new Chunk(image, 0, -layout.getDescent()));
        }
        return phrase;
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

    private PdfPCell money(Image rupee, String amount, Font font) {
        if (pi && rupee == null) {
            return cell(amount, font, Element.ALIGN_RIGHT);
        }
        Phrase text = new Phrase();
        if (amount != null && !amount.isBlank()) {
            text.add(new Chunk(rupee, 0, 0));
            text.add(new Chunk(" " + amount, font));
        }
        return cell(text, Rectangle.BOX, Element.ALIGN_RIGHT);
    }

    private PdfPTable items(TaxInvoiceView invoice, Image rupee) throws DocumentException {
        PdfPTable table = new PdfPTable(pi ? new float[] {36, 145, 44, 103, 49, 26, 57, 66}
                : new float[] {5, 21, 13, 18, 9, 6, 13, 15});
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSpacingAfter(4);
        for (String head : new String[] {"Sr No.", "Description", "GR Rate", "Required Period", "SAC/HSN", "Qty",
                pi ? "Rate/Month" : "Rate", "Total Amount"}) {
            PdfPCell cell = cell(head, bold, Element.ALIGN_CENTER);
            if (!pi) {
                cell.setBackgroundColor(new BaseColor(238, 242, 247));
            } else {
                cell.setPaddingLeft(0);
                cell.setPaddingRight(0);
            }
            table.addCell(cell);
        }
        List<TaxInvoiceLineItemView> lines = invoice.getDesignationLines();
        int number = 1;
        for (TaxInvoiceLineItemView line : lines) {
            table.addCell(cell(String.valueOf(number++), normal, Element.ALIGN_CENTER));
            table.addCell(cell(value(line.getDescription()), normal, Element.ALIGN_LEFT));
            table.addCell(pi ? cell(value(line.getGrossRateDisplay()).replace(",", ""), normal, Element.ALIGN_CENTER)
                    : money(pi ? null : rupee, line.getGrossRateDisplay(), normal));
            table.addCell(cell(line.getRequiredPeriodDisplay(), normal, Element.ALIGN_CENTER));
            table.addCell(cell(line.getSacHsn(), normal, Element.ALIGN_CENTER));
            table.addCell(cell(line.getQuantity() + ".00", normal, Element.ALIGN_CENTER));
            table.addCell(money(pi ? null : rupee, line.getRatePerMonthDisplay(), normal));
            table.addCell(money(pi ? null : rupee, line.getTotalAmountDisplay(), normal));
        }
        table.setSpacingAfter(pi ? 14 : 4);
        summary(table, rupee, "BASIC Amount", invoice.getBaseAmountDisplay());
        if (invoice.getIgstRate() != null) {
            summary(table, rupee, "IGST @ " + invoice.displayRate(invoice.getIgstRateDisplay(), pi) + "%", invoice.getIgstAmountDisplay());
        } else {
            summary(table, rupee, "SGST @ " + invoice.displayRate(invoice.getSgstRateDisplay(), pi) + "%", invoice.getSgstAmountDisplay());
            summary(table, rupee, "CGST @ " + invoice.displayRate(invoice.getCgstRateDisplay(), pi) + "%", invoice.getCgstAmountDisplay());
        }
        PdfPCell words = cell("Total (In words): " + invoice.displayWords(pi), bold, Element.ALIGN_LEFT);
        words.setColspan(7);
        table.addCell(words);
        table.addCell(money(rupee, invoice.getTotalAmountDisplay(), pi ? normal : bold));
        return table;
    }

    private void summary(PdfPTable table, Image rupee, String label, String amount) {
        PdfPCell labelCell = cell(label, pi && !label.startsWith("BASIC") ? normal : bold, Element.ALIGN_RIGHT);
        labelCell.setColspan(7);
        table.addCell(labelCell);
        table.addCell(money(pi ? null : rupee, amount, pi ? normal : bold));
    }

    private PdfPTable payment(TaxInvoiceView invoice) throws DocumentException {
        PdfPTable table = new PdfPTable(pi ? new float[] {70, 30} : new float[] {65, 35});
        table.setWidthPercentage(100);
        table.setSpacingAfter(4);
        table.setKeepTogether(true);
        Phrase bank = new Phrase("Bank Account Details for Payment\n", bold);
        if (pi) {
            bank.add(new Chunk("Name: ", bold));
            bank.add(new Chunk(value(invoice.getAccountHolderName()), normal));
            bank.add(new Chunk("\nBranch Name: ", bold));
            bank.add(new Chunk(branch(invoice), normal));
            bank.add(new Chunk("\nAccount No.: ", bold));
            bank.add(new Chunk(value(invoice.getAccountNumber()), normal));
            bank.add(new Chunk("\nIFSC: ", bold));
            bank.add(new Chunk(value(invoice.getIfscCode()), normal));
            Phrase company = new Phrase("Company Details\nPAN: ", bold);
            company.add(new Chunk(value(invoice.getPanNumber()), normal));
            company.add(new Chunk("\nGST No.: ", bold));
            company.add(new Chunk(value(invoice.getGstNumber()), normal));
            for (Phrase block : List.of(bank, company)) {
                PdfPCell field = cell(block, Rectangle.BOX, Element.ALIGN_LEFT);
                field.setPadding(5);
                field.setLeading(9, 0);
                field.setVerticalAlignment(Element.ALIGN_MIDDLE);
                table.addCell(field);
            }
            return table;
        }
        bank.add(new Chunk("Name: " + value(invoice.getAccountHolderName())
                + "\nBranch Name: " + branch(invoice) + "\nAccount No.: "
                + value(invoice.getAccountNumber()) + "\nIFSC: " + value(invoice.getIfscCode()), normal));
        Phrase company = new Phrase("Company Details\n", bold);
        company.add(new Chunk("PAN: " + value(invoice.getPanNumber()) + "\nGST No.: " + value(invoice.getGstNumber()),
                normal));
        table.addCell(cell(bank, Rectangle.BOX, Element.ALIGN_LEFT));
        table.addCell(cell(company, Rectangle.BOX, Element.ALIGN_LEFT));
        return table;
    }

    private PdfPTable terms() throws DocumentException {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(4);
        table.setKeepTogether(true);
        table.addCell(cell("Terms & Conditions", bold, Element.ALIGN_CENTER));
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
        body.setPadding(pi ? 4 : 6);
        com.itextpdf.text.List numbered = new com.itextpdf.text.List(true, 13f);
        for (String term : terms) {
            com.itextpdf.text.ListItem item = new com.itextpdf.text.ListItem(term, normal);
            item.setLeading(pi ? 8.5f : 10f);
            item.setSpacingAfter(pi ? 0 : 2f);
            item.setAlignment(Element.ALIGN_LEFT);
            numbered.add(item);
        }
        body.addElement(numbered);
        table.addCell(body);
        return table;
    }

    private PdfPTable signatures(TaxInvoiceView invoice) throws DocumentException, IOException {
        PdfPTable table = new PdfPTable(pi ? new float[] {1, 1} : new float[] {38, 24, 38});
        table.setWidthPercentage(100);
        table.setKeepTogether(true);
        PdfPCell customer = cell("Customer's Seal and Signature", bold, Element.ALIGN_CENTER);
        customer.setMinimumHeight(pi ? 85 : 108);
        customer.setPaddingBottom(7);
        customer.setVerticalAlignment(Element.ALIGN_BOTTOM);
        PdfPCell qr = cell("", normal, Element.ALIGN_CENTER);
        qr.setVerticalAlignment(Element.ALIGN_MIDDLE);
        String dataUrl = pi ? null : invoice.getQrCodeDataUrl();
        String prefix = "data:image/png;base64,";
        if (dataUrl != null && dataUrl.startsWith(prefix)) {
            Image image = Image.getInstance(Base64.getDecoder().decode(dataUrl.substring(prefix.length())));
            image.scaleToFit(48, 48);
            image.setAlignment(Element.ALIGN_CENTER);
            qr.addElement(image);
        }
        PdfPCell company = cell((pi ? "Authorized Signatory\n" : "Authorised Signatory\n") + value(invoice.getCompanyName()), bold, Element.ALIGN_CENTER);
        company.setPaddingBottom(7);
        company.setVerticalAlignment(Element.ALIGN_BOTTOM);
        table.addCell(customer);
        if (!pi) {
            table.addCell(qr);
        }
        table.addCell(company);
        return table;
    }

    /** Draws the company header and the registered address / CIN footer on every page. */
    private final class Frame extends PdfPageEventHelper {

        private final TaxInvoiceView invoice;
        private Image logo;

        Frame(TaxInvoiceView invoice) {
            this.invoice = invoice;
            try (InputStream in = ProformaPdfWriter.class.getResourceAsStream("/static/img/mahait_logo.png")) {
                if (in != null) {
                    logo = Image.getInstance(in.readAllBytes());
                    logo.scaleToFit(pi ? 56 : 52, pi ? 56 : 52);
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
                float top = document.getPageSize().getHeight() - (pi ? 28 : 22);
                if (logo != null) {
                    logo.setAbsolutePosition(pi ? 49 : left, top - 54);
                    writer.getDirectContent().addImage(logo);
                }
                Phrase heading = new Phrase("Maharashtra Information Technology Corporation Limited.",
                        FontFactory.getFont(FontFactory.HELVETICA_BOLD, pi ? 12 : 13,
                                pi ? new BaseColor(25, 68, 130) : BaseColor.BLACK));
                float textLeft = pi ? 107 : left + 62;
                float centerX = pi ? 297.5f : (textLeft + right) / 2;
                ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER, heading, centerX, top - 14,
                        0);
                ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_CENTER,
                        new Phrase("(A Government of Maharashtra Enterprise)", normal), centerX, top - 27, 0);
                var canvas = writer.getDirectContent();
                canvas.setLineWidth(0.5f);
                canvas.moveTo(textLeft, top - 34);
                canvas.lineTo(pi ? 548 : right, top - 34);
                canvas.moveTo(textLeft, top - 52);
                canvas.lineTo(pi ? 548 : right, top - 52);
                canvas.stroke();
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("Office Address : 3rd Floor, Apeejay House, Dinshaw Vacha Road, Near K. C. College, "
                                + "Churchgate, Mumbai - 400020.", pi ? FontFactory.getFont(FontFactory.HELVETICA, 8) : smallBold), pi ? 318 : centerX, top - 46, 0);
                float base = pi ? 22 : 34;
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("Registered Address : 5th Floor, Room No. 514, Annex Building, Madame Cama Road, "
                                + "Mantralaya, Mumbai City, Maharashtra - 400 032.", smallBold),
                        (left + right) / 2, base + (pi ? 14 : 10), 0);
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("Tel : 022 4512 1900  |  E-mail : info.mahait@mahait.org  |  Website : www.mahait.org",
                                smallBold), (left + right) / 2, base - (pi ? 15 : 10), 0);
                ColumnText.showTextAligned(canvas, Element.ALIGN_CENTER,
                        new Phrase("CIN : " + value(invoice.getCinNumber()) + "  |  GSTIN : "
                                + value(invoice.getGstNumber()), smallBold), (left + right) / 2, base, 0);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
