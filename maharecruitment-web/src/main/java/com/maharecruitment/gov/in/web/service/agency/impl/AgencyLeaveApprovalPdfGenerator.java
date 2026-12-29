package com.maharecruitment.gov.in.web.service.agency.impl;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.maharecruitment.gov.in.attendance.service.model.GeneratedAttendanceReportDocument;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport;

/** Dependency-free, paginated A4 PDF; WinAnsi text remains searchable, other characters use font outlines. */
@Service
public class AgencyLeaveApprovalPdfGenerator {
    private static final Charset ANSI = Charset.forName("windows-1252");
    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final int LEFT = 42, WIDTH = 511, PAGE_TOP = 750, BOTTOM = 52;

    public GeneratedAttendanceReportDocument generate(AgencyLeaveApprovalReport report) {
        Pages pages = new Pages(report);
        pages.line("Selected employees: " + report.employees().size(), true);
        pages.line("Only finally approved applications overlapping this period are shown.", false);
        pages.line("Days shown are calendar days within the selected month, not payroll deductions.", false);
        for (var employee : report.employees()) {
            pages.space(20);
            pages.line(employee.name() + " | " + show(employee.code()) + " | ID " + employee.id(), true);
            pages.line("Designation: " + show(employee.designation()) + " | Type: " + show(employee.type()), false);
            pages.line("Department: " + show(employee.department()), false);
            if (employee.leaves().isEmpty()) {
                pages.line("No finally approved leave applications in this period.", false);
            }
            for (var leave : employee.leaves()) {
                pages.space(16);
                pages.line("Leave #" + leave.id() + " | APPROVED | " + show(leave.type()), true);
                pages.line("Category: " + show(leave.category()) + " | Applied: " + time(leave.appliedAt()), false);
                pages.line("Leave dates: " + date(leave.from()) + " to " + date(leave.to())
                        + " | Calendar days in month: " + leave.calendarDaysInPeriod(), false);
                if (leave.compOffWorkDate() != null) {
                    pages.line("Comp-off work date: " + date(leave.compOffWorkDate()), false);
                }
                pages.line("Approval history (actual decision makers)", true);
                for (var decision : leave.decisions()) {
                    pages.line(show(decision.stage()) + " - " + show(decision.decision()), true);
                    pages.line("Officer: " + show(decision.name()) + " | Designation: " + show(decision.designation()), false);
                    pages.line("Decision date/time: " + time(decision.occurredAt()), false);
                    pages.line("Remarks: " + show(decision.remarks()), false);
                    if (!"Audit history".equals(decision.source())) pages.line(decision.source(), false);
                }
            }
        }
        byte[] bytes = pdf(pages.contents);
        return new GeneratedAttendanceReportDocument("agency-leave-approval-" + report.period() + ".pdf",
                "application/pdf", bytes, bytes.length);
    }

    private static String show(String value) {
        return value == null || value.isBlank() ? "Not recorded" : value.replaceAll("\\p{Cntrl}", " ");
    }
    private static String date(java.time.LocalDate value) { return value == null ? "Not recorded" : DATE.format(value); }
    private static String time(java.time.LocalDateTime value) { return value == null ? "Not recorded" : TIME.format(value); }

    private static final class Pages {
        final List<StringBuilder> contents = new ArrayList<>();
        final AgencyLeaveApprovalReport report;
        StringBuilder page;
        int y;
        Pages(AgencyLeaveApprovalReport report) { this.report = report; next(); }
        void next() {
            page = new StringBuilder();
            contents.add(page);
            text(page, "Agency Leave Approval Report", LEFT, 798, 18, true);
            y = 777;
            line(show(report.agencyName()) + " | " + MONTH.format(report.period()), false);
            y = Math.min(y - 10, PAGE_TOP);
            text(page, "Page " + contents.size(), LEFT, 30, 9, false);
        }
        void space(int amount) { if (y - amount < BOTTOM) next(); else y -= amount; }
        void line(String value, boolean bold) {
            String clean = show(value);
            Font font = font(10, bold);
            StringBuilder chunk = new StringBuilder();
            for (String word : clean.split(" +")) {
                String trial = chunk.isEmpty() ? word : chunk + " " + word;
                if (width(font, trial) > WIDTH && !chunk.isEmpty()) {
                    write(chunk.toString(), bold);
                    chunk.setLength(0);
                }
                // Unbroken identifiers or remarks also wrap instead of overflowing.
                for (int offset = 0; offset < word.length();) {
                    int cp = word.codePointAt(offset);
                    String character = new String(Character.toChars(cp));
                    if (chunk.isEmpty() && offset == 0) { /* no leading separator */ }
                    else if (offset == 0) chunk.append(' ');
                    if (width(font, chunk + character) > WIDTH && !chunk.isEmpty()) {
                        write(chunk.toString(), bold);
                        chunk.setLength(0);
                    }
                    chunk.append(character);
                    offset += Character.charCount(cp);
                }
            }
            if (!chunk.isEmpty()) write(chunk.toString(), bold);
        }
        void write(String value, boolean bold) {
            if (y < BOTTOM) next();
            text(page, value, LEFT, y, 10, bold);
            y -= 15;
        }
    }

    private static Font font(int size, boolean bold) {
        return new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
    }
    private static double width(Font font, String value) { return font.getStringBounds(value, FRC).getWidth(); }
    private static String num(double value) { return String.format(Locale.ROOT, "%.2f", value); }

    private static void text(StringBuilder out, String value, float x, float y, int size, boolean bold) {
        if (ANSI.newEncoder().canEncode(value)) {
            String hex = java.util.HexFormat.of().formatHex(value.getBytes(ANSI));
            out.append("BT /").append(bold ? "F2" : "F1").append(' ').append(size)
                    .append(" Tf ").append(num(x)).append(' ').append(num(y))
                    .append(" Td <").append(hex).append("> Tj ET\n");
            return;
        }
        // Font outlines avoid corrupting non-Latin names and do not require embedded font files.
        AffineTransform transform = new AffineTransform(1, 0, 0, -1, x, y);
        PathIterator path = new TextLayout(value, font(size, bold), FRC).getOutline(transform).getPathIterator(null);
        double[] p = new double[6];
        double cx = 0, cy = 0, sx = 0, sy = 0;
        while (!path.isDone()) {
            switch (path.currentSegment(p)) {
                case PathIterator.SEG_MOVETO -> { out.append(num(p[0])).append(' ').append(num(p[1])).append(" m\n"); cx = sx = p[0]; cy = sy = p[1]; }
                case PathIterator.SEG_LINETO -> { out.append(num(p[0])).append(' ').append(num(p[1])).append(" l\n"); cx = p[0]; cy = p[1]; }
                case PathIterator.SEG_QUADTO -> {
                    curve(out, cx + (p[0] - cx) * 2 / 3, cy + (p[1] - cy) * 2 / 3,
                            p[2] + (p[0] - p[2]) * 2 / 3, p[3] + (p[1] - p[3]) * 2 / 3, p[2], p[3]);
                    cx = p[2]; cy = p[3];
                }
                case PathIterator.SEG_CUBICTO -> { curve(out, p[0], p[1], p[2], p[3], p[4], p[5]); cx = p[4]; cy = p[5]; }
                case PathIterator.SEG_CLOSE -> { out.append("h\n"); cx = sx; cy = sy; }
                default -> throw new IllegalStateException("Unknown font path.");
            }
            path.next();
        }
        out.append("f\n");
    }

    private static void curve(StringBuilder out, double... values) {
        for (double v : values) out.append(num(v)).append(' ');
        out.append("c\n");
    }

    private static byte[] pdf(List<StringBuilder> pages) {
        List<byte[]> objects = new ArrayList<>();
        objects.add(ascii("<< /Type /Catalog /Pages 2 0 R >>"));
        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(5 + i * 2).append(" 0 R ");
        objects.add(ascii("<< /Type /Pages /Kids [" + kids + "] /Count " + pages.size() + " >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"));
        objects.add(ascii("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"));
        for (int i = 0; i < pages.size(); i++) {
            int stream = 6 + i * 2;
            objects.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents " + stream + " 0 R >>"));
            byte[] content = ascii(pages.get(i).toString());
            var bytes = new ByteArrayOutputStream();
            bytes.writeBytes(ascii("<< /Length " + content.length + " >>\nstream\n"));
            bytes.writeBytes(content);
            bytes.writeBytes(ascii("\nendstream"));
            objects.add(bytes.toByteArray());
        }
        var out = new ByteArrayOutputStream();
        out.writeBytes(ascii("%PDF-1.4\n"));
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(out.size());
            out.writeBytes(ascii((i + 1) + " 0 obj\n"));
            out.writeBytes(objects.get(i));
            out.writeBytes(ascii("\nendobj\n"));
        }
        int xref = out.size();
        out.writeBytes(ascii("xref\n0 " + (objects.size() + 1) + "\n0000000000 65535 f \n"));
        for (int offset : offsets) out.writeBytes(ascii(String.format(Locale.ROOT, "%010d 00000 n \n", offset)));
        out.writeBytes(ascii("trailer\n<< /Size " + (objects.size() + 1) + " /Root 1 0 R >>\nstartxref\n"
                + xref + "\n%%EOF\n"));
        return out.toByteArray();
    }
    private static byte[] ascii(String value) { return value.getBytes(StandardCharsets.US_ASCII); }
}
