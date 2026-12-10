package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.entity.ArrearsEntry;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.service.ArrearsService;
import com.maharecruitment.gov.in.payroll.service.BillGroupService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** Arrears for earlier months: entered here, approved here, paid through an Arrears bill. */
@Controller
@RequestMapping("/payroll/arrears")
public class ArrearsController {

    private final PayrollAccessService access;
    private final ArrearsService service;
    private final BillGroupService billGroupService;
    private final PayrollEmployeeRepository employeeRepository;
    private final PayComponentRepository componentRepository;

    public ArrearsController(PayrollAccessService access, ArrearsService service, BillGroupService billGroupService,
            PayrollEmployeeRepository employeeRepository, PayComponentRepository componentRepository) {
        this.access = access;
        this.service = service;
        this.billGroupService = billGroupService;
        this.employeeRepository = employeeRepository;
        this.componentRepository = componentRepository;
    }

    @GetMapping
    public String list(Authentication authentication, Model model) {
        if (!access.hasAny(authentication, PayrollPermission.ARREARS_MANAGE, PayrollPermission.ARREARS_APPROVE,
                PayrollPermission.MASTER_VIEW)) {
            throw new AccessDeniedException("Payroll permission ARREARS_MANAGE is required");
        }
        Map<Long, String> names = new HashMap<>();
        for (EmployeeEntity employee : employeeRepository.findAllMahait()) {
            names.put(employee.getEmployeeId(), employee.getFullName() + " (" + employee.getEmployeeCode() + ")");
        }
        model.addAttribute("entries", service.all());
        model.addAttribute("names", names);
        model.addAttribute("employees", billGroupService.eligibleEmployees());
        model.addAttribute("components", componentRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(c -> c.isActive()).toList());
        model.addAttribute("canManage", access.has(authentication, PayrollPermission.ARREARS_MANAGE));
        model.addAttribute("canApprove", access.has(authentication, PayrollPermission.ARREARS_APPROVE));
        model.addAttribute("lastMonth", YearMonth.now().minusMonths(1).toString());
        model.addAttribute("payrollTab", "arrears");
        return "payroll/arrears";
    }

    @PostMapping
    public String create(@RequestParam("employeeId") Long employeeId, @RequestParam("componentId") Long componentId,
            @RequestParam("periodFrom") String periodFrom, @RequestParam("periodTo") String periodTo,
            @RequestParam(name = "monthlyDifference", required = false) String monthlyDifference,
            @RequestParam(name = "amount", required = false) String amount,
            @RequestParam(name = "reason", required = false) String reason, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.ARREARS_MANAGE);
        try {
            ArrearsEntry entry = service.create(employeeId, componentId, ArrearsService.monthStart(periodFrom),
                    ArrearsService.monthStart(periodTo), decimal(monthlyDifference), decimal(amount), reason,
                    authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Arrears of " + entry.getAmount().toPlainString()
                    + " recorded (" + entry.getCalcDetails() + "). It is pending approval.");
        } catch (IllegalArgumentException | IllegalStateException | java.time.format.DateTimeParseException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/arrears";
    }

    @PostMapping("/{id}/approve")
    public String approve(@PathVariable("id") Long id, Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.ARREARS_APPROVE);
        try {
            service.approve(id, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Arrears approved. An Arrears bill will pay it.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/arrears";
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable("id") Long id, Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.ARREARS_APPROVE);
        try {
            service.reject(id, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Arrears rejected.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/arrears";
    }

    private static BigDecimal decimal(String value) {
        try {
            return value == null || value.isBlank() ? null : new BigDecimal(value.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid amount " + value);
        }
    }
}
