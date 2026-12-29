package com.maharecruitment.gov.in.web.controller.agency;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.recruitment.exception.RecruitmentNotificationException;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalReportService;
import com.maharecruitment.gov.in.web.service.agency.impl.AgencyLeaveApprovalPdfGenerator;

@Controller
@RequestMapping("/agency/attendance-report/download/leave-approval")
public class AgencyLeaveApprovalReportController {
    private final AgencyLeaveApprovalReportService reports;
    private final AgencyLeaveApprovalPdfGenerator pdf;
    public AgencyLeaveApprovalReportController(AgencyLeaveApprovalReportService reports,
            AgencyLeaveApprovalPdfGenerator pdf) {
        this.reports = reports;
        this.pdf = pdf;
    }

    @PostMapping("/pdf")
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
