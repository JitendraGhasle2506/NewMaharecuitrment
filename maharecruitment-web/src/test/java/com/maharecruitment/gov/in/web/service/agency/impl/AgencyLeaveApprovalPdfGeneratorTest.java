package com.maharecruitment.gov.in.web.service.agency.impl;

import static org.assertj.core.api.Assertions.assertThat;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport.Decision;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport.Employee;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport.Leave;

class AgencyLeaveApprovalPdfGeneratorTest {
    @Test
    void paginatesLongRemarksAndIncludesActorAndDesignation() {
        var decision = new Decision("Final approver", "Approved", "Officer A", "Director",
                LocalDateTime.of(2025, 12, 3, 10, 30), "Detailed remark ".repeat(500), "Audit history");
        var leave = new Leave(1L, "Casual Leave", "Full day", null, LocalDate.of(2025, 12, 4),
                LocalDate.of(2025, 12, 5), null, 2, List.of(decision));
        var report = new AgencyLeaveApprovalReport("Agency", YearMonth.of(2025, 12),
                List.of(new Employee(11L, "EMP11", "Employee A", "Developer", "INTERNAL", "IT", List.of(leave)),
                        new Employee(12L, "EMP12", "Employee Without Leave", "Developer", "INTERNAL", "IT", List.of())));
        var result = new AgencyLeaveApprovalPdfGenerator().generate(report);
        String raw = new String(result.bytes(), StandardCharsets.US_ASCII);
        assertThat(result.originalFileName()).isEqualTo("agency-leave-approval-2025-12.pdf");
        assertThat(result.size()).isEqualTo(result.bytes().length);
        assertThat(raw).startsWith("%PDF-1.4").containsPattern("/Count (?:[2-9]|[1-9][0-9]+) ").contains("%%EOF");
        assertThat(raw).contains(hex("Name: Officer A"), hex("Designation: Director"));
        assertThat(raw).contains(HexFormat.of().formatHex("Employees with leave".getBytes(StandardCharsets.US_ASCII)));
        assertThat(raw).doesNotContain(HexFormat.of().formatHex("Employee Without Leave".getBytes(StandardCharsets.US_ASCII)));
        assertThat(raw).contains("/MediaBox [0 0 842 595]", hex("Leave details"), hex("Remarks"), hex("Final approver - Approved"));
        assertThat(raw.split(hex("Leave details"), -1).length).isGreaterThan(2);
    }

    @Test
    void rendersMultipleLeavesAndApprovalStagesWithRepeatedHeaders() {
        var forward = new Decision("Reporting officer", "Forwarded", "Reporting Officer", "Project Manager",
                LocalDateTime.of(2025, 12, 2, 9, 0), "Recommended", "Audit history");
        var approval = new Decision("Final approver", "Approved", "Final Officer", "Director",
                LocalDateTime.of(2025, 12, 3, 10, 0), "Sanctioned", "Audit history");
        List<Leave> leaves = java.util.stream.LongStream.rangeClosed(1, 12)
                .mapToObj(id -> new Leave(id + 180, "Casual Leave", "Full day", LocalDateTime.of(2025, 12, 1, 8, 0),
                        LocalDate.of(2025, 12, 4), LocalDate.of(2025, 12, 5), null, 2,
                        List.of(forward, approval))).toList();
        var report = new AgencyLeaveApprovalReport("Agency", YearMonth.of(2025, 12),
                List.of(new Employee(11L, "EMP11", "Employee A", "Developer", "INTERNAL", "IT", leaves)));
        String raw = new String(new AgencyLeaveApprovalPdfGenerator().generate(report).bytes(), StandardCharsets.US_ASCII);
        assertThat(raw).contains(hex("Leave 1"), hex("Leave 12"), hex("Name: Reporting Officer"),
                hex("Name: Final Officer"), hex("Next approval"), hex("Employee A | EMP11 (continued)"), hex("Leave dates"));
        assertThat(raw).doesNotContain(hex("Leave #181"), hex("Applied:"), hex("Employee ID:"), hex("Officer:"));
        assertThat(raw.split(hex("Leave details"), -1).length).isGreaterThan(2);
    }

    @Test
    void emptyReportShowsOneMessageWithoutAnyEmployeeDetails() {
        var report = new AgencyLeaveApprovalReport("Agency", YearMonth.of(2025, 12),
                List.of(new Employee(12L, "EMP12", "Employee Without Leave", "Developer", "INTERNAL", "IT", List.of())));
        String raw = new String(new AgencyLeaveApprovalPdfGenerator().generate(report).bytes(), StandardCharsets.US_ASCII);
        assertThat(raw).contains("/Count 1 ", HexFormat.of().formatHex(
                "No approved leave applications for the selected period and employees.".getBytes(StandardCharsets.US_ASCII)));
        assertThat(raw).doesNotContain(HexFormat.of().formatHex("Employee Without Leave".getBytes(StandardCharsets.US_ASCII)));
    }

    private static String hex(String text) {
        return HexFormat.of().formatHex(text.getBytes(StandardCharsets.US_ASCII));
    }
}
