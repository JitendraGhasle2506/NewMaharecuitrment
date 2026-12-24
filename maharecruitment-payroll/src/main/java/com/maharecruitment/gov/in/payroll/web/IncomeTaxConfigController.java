package com.maharecruitment.gov.in.payroll.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.entity.IncomeTaxYear;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxConfigService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Screen 1: income tax configuration (financial year, rebate, cess, slabs, surcharge). */
@Controller
@RequestMapping("/payroll/income-tax/config")
public class IncomeTaxConfigController {

    private static final String BASE = "redirect:/payroll/income-tax/config";

    private final PayrollAccessService access;
    private final IncomeTaxConfigService service;

    public IncomeTaxConfigController(PayrollAccessService access, IncomeTaxConfigService service) {
        this.access = access;
        this.service = service;
    }

    @GetMapping
    public String page(@RequestParam(name = "yearId", required = false) Long yearId, Authentication authentication,
            Model model) {
        access.requireAny(authentication, PayrollPermission.TAX_VIEW, PayrollPermission.TAX_CONFIG_MANAGE, PayrollPermission.TAX_DECLARATION_MANAGE);
        List<IncomeTaxYear> years = service.years();
        IncomeTaxYear selected = yearId == null ? (years.isEmpty() ? null : years.get(0)) : service.year(yearId);
        model.addAttribute("years", years);
        model.addAttribute("selected", selected);
        if (selected != null) {
            model.addAttribute("slabs", service.slabs(selected.getId()));
            model.addAttribute("surcharges", service.surcharges(selected.getId()));
        }
        model.addAttribute("canManage", access.has(authentication, PayrollPermission.TAX_CONFIG_MANAGE));
        model.addAttribute("payrollTab", "income-tax-config");
        return IncomeTaxForm.VIEW_CONFIG;
    }

    @PostMapping("/year")
    public String saveYear(@RequestParam(name = "id", required = false) Long id,
            @RequestParam("financialYear") String financialYear, @RequestParam("regime") String regime,
            @RequestParam("standardDeduction") String standardDeduction, @RequestParam("rebateLimit") String rebateLimit,
            @RequestParam("maxRebate") String maxRebate, @RequestParam("cessPercent") String cessPercent,
            @RequestParam(name = "deductionsAllowed", required = false) String deductionsAllowed,
            @RequestParam(name = "roundingUnit", defaultValue = "10") String roundingUnit,
            @RequestParam(name = "effectiveDate", required = false) String effectiveDate,
            @RequestParam(name = "active", required = false) String active, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_CONFIG_MANAGE);
        try {
            IncomeTaxYear year = service.saveYear(id, financialYear, regime,
                    IncomeTaxForm.decimal(standardDeduction, "Standard deduction"),
                    IncomeTaxForm.decimal(rebateLimit, "Rebate limit"), IncomeTaxForm.decimal(maxRebate, "Maximum rebate"),
                    IncomeTaxForm.decimal(cessPercent, "Cess"), deductionsAllowed != null,
                    IncomeTaxForm.integer(roundingUnit, "Rounding unit"), IncomeTaxForm.date(effectiveDate, "Effective date"),
                    id == null || active != null, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Saved " + year.getRegime() + " regime of " + year.getFinancialYear());
            return BASE + "?yearId=" + year.getId();
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return id == null ? BASE : BASE + "?yearId=" + id;
        }
    }

    @PostMapping("/year/{yearId}/slabs")
    public String saveSlab(@PathVariable("yearId") Long yearId,
            @RequestParam(name = "slabId", required = false) Long slabId, @RequestParam("minIncome") String minIncome,
            @RequestParam(name = "maxIncome", required = false) String maxIncome,
            @RequestParam("taxPercent") String taxPercent,
            @RequestParam(name = "effectiveDate", required = false) String effectiveDate, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_CONFIG_MANAGE);
        try {
            LocalDate effective = IncomeTaxForm.date(effectiveDate, "Effective date");
            service.saveSlab(yearId, slabId, IncomeTaxForm.decimal(minIncome, "From income"),
                    IncomeTaxForm.decimalOrNull(maxIncome, "To income"), IncomeTaxForm.decimal(taxPercent, "Tax rate"),
                    effective, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Slab saved");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return BASE + "?yearId=" + yearId;
    }

    @PostMapping("/year/{yearId}/slabs/{slabId}/delete")
    public String deleteSlab(@PathVariable("yearId") Long yearId, @PathVariable("slabId") Long slabId,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_CONFIG_MANAGE);
        try {
            service.deleteSlab(yearId, slabId, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Slab deleted");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return BASE + "?yearId=" + yearId;
    }

    @PostMapping("/year/{yearId}/surcharges")
    public String addSurcharge(@PathVariable("yearId") Long yearId, @RequestParam("threshold") String threshold,
            @RequestParam("percent") String percent, Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_CONFIG_MANAGE);
        try {
            service.saveSurcharge(yearId, IncomeTaxForm.decimal(threshold, "Income above"),
                    IncomeTaxForm.decimal(percent, "Surcharge"), authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Surcharge saved");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return BASE + "?yearId=" + yearId;
    }

    @PostMapping("/year/{yearId}/surcharges/{surchargeId}/delete")
    public String deleteSurcharge(@PathVariable("yearId") Long yearId, @PathVariable("surchargeId") Long surchargeId,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_CONFIG_MANAGE);
        try {
            service.deleteSurcharge(yearId, surchargeId, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Surcharge deleted");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return BASE + "?yearId=" + yearId;
    }
}
