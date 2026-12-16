package com.maharecruitment.gov.in.web.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

import com.maharecruitment.gov.in.common.dto.SessionUserDTO;
import com.maharecruitment.gov.in.web.service.dashboard.HodDashboardService;

import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class HodDashboardController {
    private final HodDashboardService dashboardService;

    @GetMapping({ "/hod1/dashboard", "/stm/dashboard" })
    public String dashboard(HttpSession session, Model model) {
        SessionUserDTO user = (SessionUserDTO) session.getAttribute("SESSION_USER");
        if (user == null || user.id() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Your session has expired.");
        }
        model.addAttribute("dashboard", dashboardService.getDashboard(user.id()));
        model.addAttribute("hierarchyApi", "/hod1/api/employee-hierarchy");
        model.addAttribute("hierarchyPhotoApi", "/hod1/api/employee-hierarchy/photo");
        model.addAttribute("hierarchySelfMode", true);
        boolean stmOnly = user.roles() != null
                && user.roles().contains("ROLE_STM")
                && !user.roles().contains("ROLE_HOD");
        model.addAttribute("dashboardTitle", stmOnly ? "STM Dashboard" : "HOD Dashboard");
        return "role/hod_dashboard";
    }
}
