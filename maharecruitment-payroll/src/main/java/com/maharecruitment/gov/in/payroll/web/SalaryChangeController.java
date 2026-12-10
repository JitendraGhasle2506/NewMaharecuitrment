package com.maharecruitment.gov.in.payroll.web;

import java.io.IOException;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.SalaryChangeExcelExporter;
import com.maharecruitment.gov.in.payroll.service.SalaryChangeService;

/** Previous month against current month, component by component, for HR to review before approving a bill. */
@Controller
@RequestMapping("/payroll/salary-change")
public class SalaryChangeController {

    private final PayrollAccessService access;
    private final SalaryChangeService service;
    private final SalaryChangeExcelExporter exporter;

    public SalaryChangeController(PayrollAccessService access, SalaryChangeService service,
            SalaryChangeExcelExporter exporter) {
        this.access = access;
        this.service = service;
        this.exporter = exporter;
    }

    @GetMapping
    public String statement(@RequestParam(name = "month", required = false) Integer month,
            @RequestParam(name = "year", required = false) Integer year,
            @RequestParam(name = "all", required = false) String all,
            @RequestParam(name = "runId", required = false) Long runId,
            @RequestParam(name = "from", required = false) String from, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.STATEMENT_VIEW);
        LocalDate defaultMonth = LocalDate.now().minusMonths(1);
        int m = month == null ? defaultMonth.getMonthValue() : month;
        int y = year == null ? defaultMonth.getYear() : year;
        boolean changesOnly = all == null;
        model.addAttribute("statement", service.compare(y, m, changesOnly));
        model.addAttribute("month", m);
        model.addAttribute("year", y);
        model.addAttribute("changesOnly", changesOnly);
        model.addAttribute("months", monthNames());
        // set when the page was opened from a bill, so it can offer a way back to that bill
        model.addAttribute("runId", runId);
        // opened from the Payroll runs list: go back to that list instead of a single bill
        model.addAttribute("fromRuns", "runs".equals(from));
        model.addAttribute("canExport", access.has(authentication, PayrollPermission.REPORT_EXPORT));
        model.addAttribute("payrollTab", "salary-change");
        return "payroll/salary-change";
    }

    @GetMapping("/export.xlsx")
    public ResponseEntity<byte[]> export(@RequestParam("month") int month, @RequestParam("year") int year,
            @RequestParam(name = "all", required = false) String all, Authentication authentication) throws IOException {
        access.require(authentication, PayrollPermission.STATEMENT_VIEW);
        access.require(authentication, PayrollPermission.REPORT_EXPORT);
        byte[] body = exporter.export(service.compare(year, month, all == null));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"salary-change-" + year + "-"
                        + String.format("%02d", month) + ".xlsx\"")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(body);
    }

    private static List<String[]> monthNames() {
        List<String[]> months = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            months.add(new String[] { String.valueOf(m), Month.of(m).getDisplayName(TextStyle.FULL, Locale.ENGLISH) });
        }
        return months;
    }
}
