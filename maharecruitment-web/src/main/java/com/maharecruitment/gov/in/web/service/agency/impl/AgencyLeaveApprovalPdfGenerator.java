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
import java.util.Objects;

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
    private static final int PAGE_WIDTH = 842, PAGE_HEIGHT = 595, LEFT = 32, WIDTH = 778, BOTTOM = 45;
    private static final int[] COLUMN_WIDTHS = {108, 110, 46, 245, 109, 160};
    private static final String[] COLUMN_HEADERS = {"Leave details", "Leave dates", "Days", "Approval / name / designation", "Decision date/time", "Remarks"};
    private static final int CELL_FONT = 11, CELL_LINE = 14, CELL_PADDING = 7;
    private static final String NAVY = "0.09 0.20 0.31", TEAL = "0.06 0.38 0.40",
            INK = "0.13 0.20 0.27", MUTED = "0.29 0.37 0.44", PALE = "0.92 0.96 0.97",
            LINE = "0.83 0.88 0.90", WHITE = "1 1 1", STRIPE = "0.96 0.98 0.99";

    public GeneratedAttendanceReportDocument generate(AgencyLeaveApprovalReport report) {
        report = new AgencyLeaveApprovalReport(report.agencyName(), report.period(),
                report.employees().stream().filter(employee -> !employee.leaves().isEmpty()).toList());
        Pages pages = new Pages(report);
        pages.summary();
        pages.line("Only finally approved applications overlapping this period are shown.", false);
        pages.line("Days are calendar days within the selected month, not payroll deductions; counted once per leave.", false);
        if (report.employees().isEmpty()) {
            pages.space(18);
            pages.band("No approved leave applications for the selected period and employees.", PALE, MUTED, 11);
        }
        for (var employee : report.employees()) {
            pages.beginEmployee(employee);
            int leaveNumber = 0;
            for (var leave : employee.leaves()) {
                boolean first = true;
                String background = leaveNumber++ % 2 == 0 ? WHITE : STRIPE;
                var decisions = leave.decisions();
                if (decisions.isEmpty()) {
                    pages.leaveRow(leave, leaveNumber, null, true, background);
                } else {
                    for (var decision : decisions) {
                        pages.leaveRow(leave, leaveNumber, decision, first, background);
                        first = false;
                    }
                }
            }
            pages.endEmployee();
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
        String employeeContext, employeeDetails, rowContext;
        boolean tableActive, tableHasRows;
        Pages(AgencyLeaveApprovalReport report) { this.report = report; next(); }
        void next() {
            page = new StringBuilder();
            contents.add(page);
            rectangle(page, 0, PAGE_HEIGHT - 8, PAGE_WIDTH, 8, TEAL);
            coloredText(page, "LEAVE APPROVAL REPORT", LEFT, PAGE_HEIGHT - 35, 20, true, NAVY);
            y = PAGE_HEIGHT - 55;
            // Agency labels are wrapped rather than truncated, including multi-word local-language names.
            for (String value : wrap(show(report.agencyName()), 11, false, WIDTH)) {
                coloredText(page, value, LEFT, y, 11, false, MUTED); y -= 15;
            }
            coloredText(page, MONTH.format(report.period()), LEFT, y, 11, true, TEAL);
            y -= 13;
            rectangle(page, LEFT, y, WIDTH, 1, LINE); y -= 15;
            if (tableActive) {
                employeeHeader(true);
                if (rowContext != null) {
                    line(rowContext + " (continued)", true);
                }
                tableHeader();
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
                rectangle(page, x, y - 41, cardWidth, 48, PALE);
                coloredText(page, labels[i], x + 10, y - 9, 10, true, MUTED);
                coloredText(page, values[i], x + 10, y - 34, 22, true, NAVY);
            }
            y -= 58;
        }
        void beginEmployee(AgencyLeaveApprovalReport.Employee employee) {
            space(12);
            employeeContext = show(employee.name()) + " | " + show(employee.code());
            employeeDetails = "Designation: " + show(employee.designation())
                    + "  |  Type: " + show(employee.type())
                    + (employee.department() == null || employee.department().isBlank() ? "" : "  |  Department: " + show(employee.department()));
            ensure(150);
            employeeHeader(false);
            tableActive = true;
            tableHeader();
        }
        void employeeHeader(boolean continued) {
            band(employeeContext + (continued ? " (continued)" : ""), NAVY, WHITE, 13);
            line(employeeDetails, false);
            space(4);
        }
        void tableHeader() {
            int height = 29;
            rectangle(page, LEFT, y - height, WIDTH, height, TEAL);
            int x = LEFT;
            for (int i = 0; i < COLUMN_HEADERS.length; i++) {
                List<String> lines = wrap(COLUMN_HEADERS[i], 10, true, COLUMN_WIDTHS[i] - 2 * CELL_PADDING);
                int baseline = y - 12;
                for (String line : lines) {
                    coloredText(page, line, x + CELL_PADDING, baseline, 10, true, WHITE);
                    baseline -= 11;
                }
                x += COLUMN_WIDTHS[i];
            }
            y -= height;
            tableHasRows = false;
        }
        void endEmployee() {
            tableActive = false;
            employeeContext = employeeDetails = rowContext = null;
        }
        void leaveRow(AgencyLeaveApprovalReport.Leave leave, int leaveNumber, AgencyLeaveApprovalReport.Decision decision,
                boolean first, String background) {
            String reference = "Leave " + leaveNumber;
            String[] details = first ? new String[] {reference, show(leave.type()), show(leave.category())}
                    : new String[] {reference, "Next approval"};
            List<String> dates = new ArrayList<>();
            if (first) {
                if (Objects.equals(leave.from(), leave.to())) {
                    dates.add(date(leave.from()));
                } else {
                    dates.add("From: " + date(leave.from()));
                    dates.add("To: " + date(leave.to()));
                }
                if (leave.compOffWorkDate() != null) dates.add("Comp-off: " + date(leave.compOffWorkDate()));
            }
            String[] approval = decision == null ? new String[] {"Approval details not recorded"}
                    : new String[] {show(decision.stage()) + " - " + show(decision.decision()),
                        "Name: " + show(decision.name()), "Designation: " + show(decision.designation())};
            List<String> remarks = new ArrayList<>();
            if (decision != null) {
                remarks.add(decision.remarks() == null || decision.remarks().isBlank() ? "-" : show(decision.remarks()));
                if (!"Audit history".equals(decision.source())) remarks.add(show(decision.source()));
            }
            List<List<CellLine>> cells = List.of(
                    cell(0, true, details),
                    cell(1, false, dates.toArray(String[]::new)),
                    cell(2, true, first ? new String[] {String.valueOf(leave.calendarDaysInPeriod())} : new String[0]),
                    cell(3, true, approval),
                    cell(4, false, decision == null ? new String[] {"Not recorded"} : new String[] {time(decision.occurredAt())}),
                    cell(5, false, remarks.toArray(String[]::new)));
            int lines = cells.stream().mapToInt(List::size).max().orElse(1);
            int capacity = rowCapacity();
            // Prefer intact ordinary rows, but fill available space with oversized remarks
            // instead of leaving most of a page blank.
            if (lines > capacity && tableHasRows && (capacity < 5 || lines <= 20)) next();
            int start = 0;
            while (start < lines) {
                capacity = rowCapacity();
                if (capacity < 1) {
                    next();
                    capacity = rowCapacity();
                }
                int count = Math.min(lines - start, capacity);
                int height = count * CELL_LINE + 2 * CELL_PADDING;
                rectangle(page, LEFT, y - height, WIDTH, height, background);
                int x = LEFT;
                for (int column = 0; column < cells.size(); column++) {
                    var content = cells.get(column);
                    for (int i = start; i < Math.min(start + count, content.size()); i++) {
                        CellLine item = content.get(i);
                        coloredText(page, item.text(), x + CELL_PADDING, y - CELL_PADDING - CELL_FONT - (i - start) * CELL_LINE,
                                CELL_FONT, item.bold(), item.bold() ? NAVY : INK);
                    }
                    rectangle(page, x, y - height, .5f, height, LINE);
                    x += COLUMN_WIDTHS[column];
                }
                rectangle(page, x - .5f, y - height, .5f, height, LINE);
                rectangle(page, LEFT, y - height, WIDTH, first && start == 0 ? 1 : .5f, LINE);
                y -= height;
                tableHasRows = true;
                start += count;
                if (start < lines) {
                    rowContext = reference + " | " + (decision == null ? "Approval details" : show(decision.name()));
                    next();
                }
            }
            rowContext = null;
        }
        int rowCapacity() { return (y - BOTTOM - 2 * CELL_PADDING) / CELL_LINE; }
        List<CellLine> cell(int column, boolean boldFirst, String... paragraphs) {
            List<CellLine> result = new ArrayList<>();
            for (int i = 0; i < paragraphs.length; i++) {
                boolean bold = boldFirst && i == 0;
                for (String line : wrap(show(paragraphs[i]), CELL_FONT, bold, COLUMN_WIDTHS[column] - 2 * CELL_PADDING)) {
                    result.add(new CellLine(line, bold));
                }
            }
            return result;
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
                rectangle(out, LEFT, 35, WIDTH, 1, LINE);
                coloredText(out, "Agency leave approval report", LEFT, 21, 9, false, MUTED);
                coloredText(out, "Page " + (i + 1) + " of " + contents.size(), PAGE_WIDTH - 116, 21, 9, false, MUTED);
            }
        }
    }

    private record CellLine(String text, boolean bold) {}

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
            objects.add(ascii("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + PAGE_WIDTH + " " + PAGE_HEIGHT + "] "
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
