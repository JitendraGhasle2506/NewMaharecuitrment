package com.maharecruitment.gov.in.payroll.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.service.Form16Service;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.TdsChallanService;

/** TDS challans (one per month of deduction) and quarterly return receipt numbers, printed on Form 16 Part A. */
@Controller
@RequestMapping("/payroll/form16/challans")
public class TdsChallanController {

    private final PayrollAccessService access;
    private final TdsChallanService service;
    private final Form16Service form16Service;

    public TdsChallanController(PayrollAccessService access, TdsChallanService service, Form16Service form16Service) {
        this.access = access;
        this.service = service;
        this.form16Service = form16Service;
    }

    @GetMapping
    public String page(@RequestParam(name = "fy", required = false) String fy, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.FORM16_MANAGE);
        String year;
        try {
            year = IncomeTaxForm.financialYear(fy);
        } catch (IllegalArgumentException ex) {
            year = IncomeTaxForm.financialYear(null);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        model.addAttribute("fy", year);
        model.addAttribute("challans", service.challans(year));
        model.addAttribute("quarters", service.quarters(year));
        model.addAttribute("deductor", form16Service.deductor());
        model.addAttribute("payrollTab", "form16-challans");
        return "payroll/form16-challans";
    }

    @PostMapping
    public String saveChallan(@RequestParam("fy") String fy, @RequestParam("month") String month,
            @RequestParam("bsrCode") String bsrCode, @RequestParam("challanSerial") String challanSerial,
            @RequestParam("depositDate") String depositDate,
            @RequestParam(name = "amount", required = false) String amount,
            @RequestParam(name = "remarks", required = false) String remarks, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.FORM16_MANAGE);
        try {
            service.saveChallan(fy, IncomeTaxForm.month(month), bsrCode, challanSerial,
                    IncomeTaxForm.date(depositDate, "Deposit date"), IncomeTaxForm.decimalOrNull(amount, "Challan amount"),
                    remarks, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Challan saved");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/form16/challans?fy=" + fy;
    }

    @PostMapping("/{id}/delete")
    public String deleteChallan(@PathVariable("id") Long id, @RequestParam("fy") String fy, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.FORM16_MANAGE);
        try {
            service.deleteChallan(id, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Challan deleted");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/form16/challans?fy=" + fy;
    }

    @PostMapping("/receipts")
    public String saveReceipt(@RequestParam("fy") String fy, @RequestParam("quarter") int quarter,
            @RequestParam("receiptNumber") String receiptNumber, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.FORM16_MANAGE);
        try {
            service.saveReceipt(fy, quarter, receiptNumber, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Receipt number for quarter " + quarter + " saved");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/form16/challans?fy=" + fy;
    }
}
