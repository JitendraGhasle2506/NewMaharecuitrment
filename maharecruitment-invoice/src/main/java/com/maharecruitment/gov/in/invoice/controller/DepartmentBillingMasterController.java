package com.maharecruitment.gov.in.invoice.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.invoice.proforma.ProformaActorResolver;
import com.maharecruitment.gov.in.invoice.service.DepartmentBillingMaster;
import com.maharecruitment.gov.in.invoice.service.DepartmentTaxInvoiceGenerationService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping(DepartmentBillingMasterController.PATH)
public class DepartmentBillingMasterController {
    public static final String PATH = "/auditor/department-billing-master";
    private static final String VIEW = "invoice/department-billing-master";

    private final DepartmentBillingMaster master;
    private final DepartmentTaxInvoiceGenerationService departments;
    private final ProformaActorResolver actors;

    @GetMapping
    public String show(@RequestParam(required = false) Long departmentId, Authentication authentication, Model model) {
        actors.requireLevelOne(authentication);
        BillingForm form = master.find(departmentId)
                .map(details -> new BillingForm(departmentId, details.gstin(), details.billingAddress()))
                .orElseGet(() -> new BillingForm(departmentId, null, null));
        model.addAttribute("billing", form);
        return render(model, departmentId);
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("billing") BillingForm form, BindingResult errors,
            Authentication authentication, Model model, RedirectAttributes redirect) {
        actors.requireLevelOne(authentication);
        if (errors.hasErrors()) {
            return render(model, form.departmentId());
        }
        if (!master.save(form.departmentId(), form.gstin(), form.billingAddress(), authentication.getName())) {
            errors.rejectValue("departmentId", "department.invalid", "Select an existing department.");
            return render(model, form.departmentId());
        }
        redirect.addAttribute("departmentId", form.departmentId());
        redirect.addFlashAttribute("successMessage", "Department billing details saved.");
        return "redirect:" + PATH;
    }

    private String render(Model model, Long departmentId) {
        model.addAttribute("departments", departments.getDepartmentOptions());
        model.addAttribute("savedBilling", master.listSaved());
        model.addAttribute("billingHistory", master.history(departmentId));
        return VIEW;
    }

    public record BillingForm(
            @NotNull(message = "Select a department.") Long departmentId,
            @Pattern(regexp = "(?i)\\s*(?:[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z])?\\s*",
                    message = "Enter a valid 15-character GSTIN or leave it blank.") String gstin,
            @NotBlank(message = "Enter the billing address.")
            @Size(max = 2000, message = "Billing address must be 2,000 characters or fewer.") String billingAddress) { }
}
