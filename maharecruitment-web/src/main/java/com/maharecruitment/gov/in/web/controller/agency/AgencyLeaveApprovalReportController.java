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
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalReportService;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalPdfGenerator;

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
            model.addAttribute("report", report);
            model.addAttribute("months", IntStream.rangeClosed(1, 12).mapToObj(Month::of)
                    .map(month -> month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)).toList());
            model.addAttribute("years", IntStream.rangeClosed(2020, report.period().getYear() + 1).boxed().toList());
            return "agency/leave-approval-report";
        } catch (RecruitmentNotificationException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/agency/dashboard";
        }
    }

    @PostMapping({"/agency/leave-approval-report/download/pdf", "/agency/attendance-report/download/leave-approval/pdf"})
    public ResponseEntity<byte[]> download(@RequestParam int month, @RequestParam int year,
            @RequestParam(name = "employeeIds", required = false) List<Long> employeeIds, Principal principal) {
        if (principal == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        try {
            var document = pdf.generate(reports.build(principal.getName(), month, year, employeeIds));
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                    .contentLength(document.size()).cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                            .filename(document.originalFileName(), StandardCharsets.UTF_8).build().toString())
                    .body(document.bytes());
        } catch (RecruitmentNotificationException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        }
    }
}
