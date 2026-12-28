package com.maharecruitment.gov.in.payroll.web;

import java.time.YearMonth;
import java.util.List;
import java.util.Locale;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxCalculation;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxProjectionService;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Screen 3: income tax calculation of one employee, with its history. */
@Controller
@RequestMapping("/payroll/income-tax/calculation")
public class IncomeTaxCalculationController {

    private final PayrollAccessService access;
    private final IncomeTaxProjectionService projection;
    private final IncomeTaxService taxService;
    private final PayrollEmployeeRepository employeeRepository;

    public IncomeTaxCalculationController(PayrollAccessService access, IncomeTaxProjectionService projection,
            IncomeTaxService taxService, PayrollEmployeeRepository employeeRepository) {
        this.access = access;
        this.projection = projection;
        this.taxService = taxService;
        this.employeeRepository = employeeRepository;
    }

    @GetMapping
    public String page(@RequestParam(name = "employeeId", required = false) Long employeeId,
            @RequestParam(name = "month", required = false) String month, Authentication authentication, Model model) {
        access.requireAny(authentication, PayrollPermission.TAX_VIEW, PayrollPermission.TAX_CONFIG_MANAGE, PayrollPermission.TAX_DECLARATION_MANAGE);
        YearMonth asOf;
        try {
            asOf = IncomeTaxForm.month(month);
        } catch (IllegalArgumentException ex) {
            asOf = YearMonth.now();
            model.addAttribute("errorMessage", ex.getMessage());
        }
        model.addAttribute("employees", employeeRepository.findActiveMahait());
        model.addAttribute("employeeId", employeeId);
        model.addAttribute("month", asOf.toString());
        if (employeeId != null) {
            try {
                var projected = projection.calculate(employeeId, asOf, false, authentication.getName());
                if (projected.isPresent()) {
                    model.addAttribute("projected", projected.get());
                } else {
                    model.addAttribute("errorMessage", "No income tax rules are set up for "
                            + IncomeTaxService.financialYearOf(asOf) + ". Add them under Income Tax Configuration.");
                }
            } catch (IllegalArgumentException | IllegalStateException ex) {
                model.addAttribute("errorMessage", ex.getMessage());
            }
            List<EmployeeTaxCalculation> history = taxService.history(employeeId, IncomeTaxService.financialYearOf(asOf));
            model.addAttribute("history", history);
        }
        model.addAttribute("canSave", access.has(authentication, PayrollPermission.TAX_DECLARATION_MANAGE));
        model.addAttribute("payrollTab", "income-tax-calculation");
        return IncomeTaxForm.VIEW_CALCULATION;
    }

    @PostMapping("/save")
    public String save(@RequestParam("employeeId") Long employeeId, @RequestParam("month") String month,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_DECLARATION_MANAGE);
        try {
            projection.calculate(employeeId, IncomeTaxForm.month(month), true, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Calculation saved to the employee's history");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/income-tax/calculation?employeeId=" + employeeId + "&month="
                + month.toLowerCase(Locale.ROOT);
    }
}
