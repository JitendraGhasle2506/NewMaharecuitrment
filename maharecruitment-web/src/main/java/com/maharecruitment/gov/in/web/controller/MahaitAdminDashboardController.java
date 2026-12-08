package com.maharecruitment.gov.in.web.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.maharecruitment.gov.in.web.service.dashboard.MahaitAttendanceDashboardService;
import com.maharecruitment.gov.in.web.service.dashboard.MahaitAttendanceDashboardService.Status;

@Controller
@PreAuthorize("hasAuthority('ROLE_MAHAIT_ADMIN')")
public class MahaitAdminDashboardController {

    private final MahaitAttendanceDashboardService dashboardService;

    public MahaitAdminDashboardController(MahaitAttendanceDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/mahait-admin/dashboard")
    public String dashboard(Model model) {
        LocalDate today = LocalDate.now();
        var summary = dashboardService.summarize(today);

        model.addAttribute("today", today);
        model.addAttribute("metrics", List.of(
                new Metric("Total employees", summary.total(), "primary"),
                new Metric("Present", summary.count(Status.PRESENT), "success"),
                new Metric("Absent", summary.count(Status.ABSENT), "danger")));
        return "mahait-admin/dashboard";
    }

    public record Metric(String label, long count, String color) {
    }
}
