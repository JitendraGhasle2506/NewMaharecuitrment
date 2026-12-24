package com.maharecruitment.gov.in.web.controller;

import java.security.Principal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.web.service.hr.ResignationApprovalService;

/** HOD / project-manager screen to accept (with last working date) or hold a resignation. */
@Controller
@RequestMapping("/reporting-manager/resignations")
@PreAuthorize("hasAnyAuthority('ROLE_HOD','ROLE_STM','ROLE_PM','ROLE_COO','ROLE_CTO','ROLE_CFO','ROLE_MD')")
public class ResignationApprovalController {

    private final ResignationApprovalService service;

    public ResignationApprovalController(ResignationApprovalService service) {
        this.service = service;
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        model.addAttribute("records", service.listFor(principal.getName()));
        model.addAttribute("today", LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")));
        return "employee/resignation-approvals";
    }

    @PostMapping("/{id}/accept")
    public String accept(@PathVariable Long id,
            @RequestParam("lastWorkingDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate lastWorkingDate,
            @RequestParam(value = "remarks", required = false) String remarks,
            Principal principal, RedirectAttributes redirect) {
        return run(redirect, "Resignation accepted. HR has been informed to start exit formalities.",
                () -> service.accept(principal.getName(), id, lastWorkingDate, remarks));
    }

    @PostMapping("/{id}/hold")
    public String hold(@PathVariable Long id, @RequestParam(value = "remarks", required = false) String remarks,
            Principal principal, RedirectAttributes redirect) {
        return run(redirect, "Resignation put on hold. HR has been informed.",
                () -> service.hold(principal.getName(), id, remarks));
    }

    private String run(RedirectAttributes redirect, String success, Runnable action) {
        try {
            action.run();
            redirect.addFlashAttribute("successMessage", success);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirect.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/reporting-manager/resignations";
    }
}
