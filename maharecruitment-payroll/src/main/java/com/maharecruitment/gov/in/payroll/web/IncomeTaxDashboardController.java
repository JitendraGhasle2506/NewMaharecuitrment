package com.maharecruitment.gov.in.payroll.web;

import java.time.YearMonth;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.service.IncomeTaxProjectionService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Screen 4: income tax dashboard of a financial year. */
@Controller
@RequestMapping("/payroll/income-tax/dashboard")
public class IncomeTaxDashboardController {

    private final PayrollAccessService access;
    private final IncomeTaxProjectionService projection;

    public IncomeTaxDashboardController(PayrollAccessService access, IncomeTaxProjectionService projection) {
        this.access = access;
        this.projection = projection;
    }

    @GetMapping
    public String page(@RequestParam(name = "fy", required = false) String fy, Authentication authentication,
            Model model) {
        access.requireAny(authentication, PayrollPermission.TAX_VIEW, PayrollPermission.TAX_CONFIG_MANAGE, PayrollPermission.TAX_DECLARATION_MANAGE);
        String year;
        try {
            year = IncomeTaxForm.financialYear(fy);
        } catch (IllegalArgumentException ex) {
            year = IncomeTaxForm.financialYear(null);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        model.addAttribute("summary", projection.summary(year));
        model.addAttribute("fy", year);
        model.addAttribute("month", YearMonth.now().toString());
        model.addAttribute("canCalculate", access.has(authentication, PayrollPermission.TAX_DECLARATION_MANAGE));
        model.addAttribute("payrollTab", "income-tax-dashboard");
        return IncomeTaxForm.VIEW_DASHBOARD;
    }

    @PostMapping("/recalculate")
    public String recalculate(@RequestParam("fy") String fy, @RequestParam("month") String month,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_DECLARATION_MANAGE);
        try {
            int[] result = projection.calculateAll(IncomeTaxForm.month(month), authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Calculated " + result[0] + " employee(s); "
                    + result[1] + " skipped (no salary for the month or no tax rules).");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/income-tax/dashboard?fy=" + fy;
    }
}
