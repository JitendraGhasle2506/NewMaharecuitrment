package com.maharecruitment.gov.in.web.controller.agency;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalReportService;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalPdfGenerator;
import com.maharecruitment.gov.in.web.service.agency.model.AgencyLeaveApprovalReport;

@Controller
public class AgencyLeaveApprovalReportController {
    private final AgencyLeaveApprovalReportService reports;
    private final AgencyLeaveApprovalPdfGenerator pdf;
    public AgencyLeaveApprovalReportController(AgencyLeaveApprovalReportService reports,
            AgencyLeaveApprovalPdfGenerator pdf) {
        this.reports = reports;
        this.pdf = pdf;
    }

    @GetMapping("/agency/leave-approval-report")
    public String page(Model model, Principal principal, RedirectAttributes redirectAttributes) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) return "redirect:/login";
        try {
            var report = reports.selectionPage(principal.getName());
            populatePage(model, report, false);
            return "agency/leave-approval-report";
        } catch (RecruitmentNotificationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/agency/dashboard";
        }
    }

    @GetMapping("/hr/leave-approval-report")
    @PreAuthorize("hasAuthority('ROLE_HR')")
    public String hrPage(@RequestParam(required = false) Long agencyId, Model model, RedirectAttributes redirectAttributes) {
        try {
            var report = reports.hrSelectionPage(agencyId);
            populatePage(model, report, true);
            model.addAttribute("agencies", reports.hrAgencies());
            model.addAttribute("selectedAgencyId", agencyId);
            return "agency/leave-approval-report";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/hr/leave-approval-report";
        }
    }

    private static void populatePage(Model model, AgencyLeaveApprovalReport report, boolean hrMode) {
        model.addAttribute("report", report);
        model.addAttribute("hrMode", hrMode);
        model.addAttribute("months", IntStream.rangeClosed(1, 12).mapToObj(Month::of)
                .map(month -> month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)).toList());
        model.addAttribute("years", IntStream.rangeClosed(2020, report.period().getYear() + 1).boxed().toList());
    }

    @PostMapping({"/agency/leave-approval-report/download/pdf", "/agency/attendance-report/download/leave-approval/pdf"})
    public ResponseEntity<byte[]> download(@RequestParam int month, @RequestParam int year,
            @RequestParam(name = "employeeIds", required = false) List<Long> employeeIds, Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            return pdfResponse(reports.build(principal.getName(), month, year, employeeIds));
        } catch (RecruitmentNotificationException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        }
    }

    @PostMapping("/hr/leave-approval-report/download/pdf")
    @PreAuthorize("hasAuthority('ROLE_HR')")
    public ResponseEntity<byte[]> hrDownload(@RequestParam Long agencyId, @RequestParam int month,
            @RequestParam int year, @RequestParam(name = "employeeIds", required = false) List<Long> employeeIds) {
        try {
            return pdfResponse(reports.buildForHrAgency(agencyId, month, year, employeeIds));
        } catch (RecruitmentNotificationException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        }
    }

    private ResponseEntity<byte[]> pdfResponse(AgencyLeaveApprovalReport report) {
        var document = pdf.generate(report);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .contentLength(document.size()).cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(document.originalFileName(), StandardCharsets.UTF_8).build().toString())
                .body(document.bytes());
    }
}
