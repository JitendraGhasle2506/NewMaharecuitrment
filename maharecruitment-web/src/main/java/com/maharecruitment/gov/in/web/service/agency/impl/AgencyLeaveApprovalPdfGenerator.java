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
    private static final int LEFT = 38, WIDTH = 519, BOTTOM = 52;
    private static final String NAVY = "0.09 0.20 0.31", TEAL = "0.06 0.38 0.40",
            INK = "0.13 0.20 0.27", MUTED = "0.29 0.37 0.44", PALE = "0.92 0.96 0.97",
            LINE = "0.83 0.88 0.90", WHITE = "1 1 1";

    public GeneratedAttendanceReportDocument generate(AgencyLeaveApprovalReport report) {
        report = new AgencyLeaveApprovalReport(report.agencyName(), report.period(),
                report.employees().stream().filter(employee -> !employee.leaves().isEmpty()).toList());
        Pages pages = new Pages(report);
        pages.summary();
        pages.line("Only finally approved applications overlapping this period are shown.", false);
        pages.line("Days shown are calendar days within the selected month, not payroll deductions.", false);
        if (report.employees().isEmpty()) {
            pages.space(18);
            pages.band("No approved leave applications for the selected period and employees.", PALE, MUTED, 11);
        }
        for (var employee : report.employees()) {
            pages.employeeContext = null;
            pages.leaveContext = null;
            pages.space(18);
            pages.ensure(110);
            pages.band(show(employee.name()) + "  |  " + show(employee.code()), NAVY, WHITE, 13);
            pages.employeeContext = show(employee.name()) + " | " + show(employee.code());
            pages.line("Employee ID: " + employee.id(), false);
            pages.line("Designation: " + show(employee.designation()) + " | Type: " + show(employee.type()), false);
            pages.line("Department: " + show(employee.department()), false);
            for (var leave : employee.leaves()) {
                pages.leaveContext = null;
                pages.space(12);
                pages.ensure(124);
                pages.band("Leave #" + leave.id() + "  |  " + show(leave.type()) + "  |  APPROVED", PALE, TEAL, 12);
                pages.leaveContext = "Leave #" + leave.id() + " | " + show(leave.type());
                pages.line("Category: " + show(leave.category()) + " | Applied: " + time(leave.appliedAt()), false);
                pages.line("Leave dates: " + date(leave.from()) + " to " + date(leave.to())
                        + " | Calendar days in month: " + leave.calendarDaysInPeriod(), false);
                if (leave.compOffWorkDate() != null) {
                    pages.line("Comp-off work date: " + date(leave.compOffWorkDate()), false);
                }
                pages.space(5);
                pages.ensure(109);
                pages.line("APPROVAL HISTORY - ACTUAL DECISION MAKERS", true);
                for (var decision : leave.decisions()) {
                    pages.ensure(92);
                    pages.band(show(decision.stage()) + " - " + show(decision.decision()), PALE, NAVY, 11);
                    pages.line("Officer: " + show(decision.name()) + " | Designation: " + show(decision.designation()), false);
                    pages.line("Decision date/time: " + time(decision.occurredAt()), false);
                    pages.line("Remarks: " + show(decision.remarks()), false);
                    if (!"Audit history".equals(decision.source())) pages.line(decision.source(), false);
                    pages.space(6);
                }
            }
        }
        pages.finish();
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
        String employeeContext, leaveContext;
        Pages(AgencyLeaveApprovalReport report) { this.report = report; next(); }
        void next() {
            page = new StringBuilder();
            contents.add(page);
            rectangle(page, 0, 832, 595, 10, TEAL);
            coloredText(page, "LEAVE APPROVAL REPORT", LEFT, 792, 20, true, NAVY);
            y = 770;
            // Agency labels are wrapped rather than truncated, including multi-word local-language names.
            for (String value : wrap(show(report.agencyName()), 11, false, WIDTH)) {
                coloredText(page, value, LEFT, y, 11, false, MUTED); y -= 15;
            }
            coloredText(page, MONTH.format(report.period()), LEFT, y, 11, true, TEAL);
            y -= 15;
            rectangle(page, LEFT, y, WIDTH, 1, LINE); y -= 20;
            if (employeeContext != null) {
                for (String value : wrap(employeeContext + " (continued)", 10, true, WIDTH)) {
                    coloredText(page, value, LEFT, y, 10, true, NAVY); y -= 14;
                }
            }
            if (leaveContext != null) {
                for (String value : wrap(leaveContext, 10, false, WIDTH)) {
                    coloredText(page, value, LEFT, y, 10, false, MUTED); y -= 14;
                }
            }
        }
        void ensure(int height) { if (y - height < BOTTOM) next(); }
        void space(int amount) { if (y - amount >= BOTTOM) y -= amount; }
        void summary() {
            long leaves = report.employees().stream().mapToLong(e -> e.leaves().size()).sum();
            long days = report.employees().stream().flatMap(e -> e.leaves().stream()).mapToLong(l -> l.calendarDaysInPeriod()).sum();
            String[] labels = {"Employees with leave", "Approved applications", "Calendar days"};
            String[] values = {String.valueOf(report.employees().size()), String.valueOf(leaves), String.valueOf(days)};
            float cardWidth = (WIDTH - 16) / 3f;
            for (int i = 0; i < labels.length; i++) {
                float x = LEFT + i * (cardWidth + 8);
                rectangle(page, x, y - 51, cardWidth, 58, PALE);
                coloredText(page, labels[i], x + 10, y - 9, 10, true, MUTED);
                coloredText(page, values[i], x + 10, y - 34, 22, true, NAVY);
            }
            y -= 68;
        }
        void band(String value, String background, String color, int size) {
            List<String> lines = wrap(show(value), size, true, WIDTH - 20);
            int lineHeight = size + 5;
            // Paint each wrapped line on a background that fits the page, including extreme names.
            ensure(lineHeight + 12);
            for (String part : lines) {
                ensure(lineHeight + 8);
                rectangle(page, LEFT, y - lineHeight, WIDTH, lineHeight + 5, background);
                coloredText(page, part, LEFT + 10, y - size + 1, size, true, color);
                y -= lineHeight;
            }
            y -= 16;
        }
        void line(String value, boolean bold) {
            for (String part : wrap(show(value), 11, bold, WIDTH - 6)) {
                ensure(17);
                coloredText(page, part, LEFT + 3, y, 11, bold, bold ? NAVY : INK);
                y -= 17;
            }
        }
        void finish() {
            for (int i = 0; i < contents.size(); i++) {
                StringBuilder out = contents.get(i);
                rectangle(out, LEFT, 44, WIDTH, 1, LINE);
                coloredText(out, "Agency leave approval report", LEFT, 29, 9, false, MUTED);
                coloredText(out, "Page " + (i + 1) + " of " + contents.size(), 486, 29, 9, false, MUTED);
            }
        }
    }

    private static List<String> wrap(String value, int size, boolean bold, float maxWidth) {
        Font font = font(size, bold);
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : value.split("\\s+")) {
            String next = current.isEmpty() ? word : current + " " + word;
            if (width(font, next) > maxWidth && !current.isEmpty()) { result.add(current.toString()); current.setLength(0); }
            if (!current.isEmpty()) current.append(' ');
            for (int offset = 0; offset < word.length();) {
                int cp = word.codePointAt(offset);
                String character = new String(Character.toChars(cp));
                if (!current.isEmpty() && width(font, current + character) > maxWidth) {
                    result.add(current.toString()); current.setLength(0);
                }
                current.append(character); offset += Character.charCount(cp);
            }
        }
        if (!current.isEmpty()) result.add(current.toString());
        return result;
    }

    private static void rectangle(StringBuilder out, float x, float y, float w, float h, String color) {
        out.append("q ").append(color).append(" rg ").append(num(x)).append(' ').append(num(y)).append(' ')
                .append(num(w)).append(' ').append(num(h)).append(" re f Q\n");
    }

    private static void coloredText(StringBuilder out, String value, float x, float y, int size, boolean bold, String color) {
        out.append("q ").append(color).append(" rg\n");
        text(out, value, x, y, size, bold);
        out.append("Q\n");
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
