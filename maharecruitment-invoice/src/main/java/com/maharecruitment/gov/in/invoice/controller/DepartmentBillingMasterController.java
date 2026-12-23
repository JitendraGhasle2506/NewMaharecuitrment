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
import com.maharecruitment.gov.in.invoice.service.DepartmentBillingMaster.BillingDetails;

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
    private static final String RECORDS_VIEW = "invoice/department-billing-records";

    private final DepartmentBillingMaster master;
    private final ProformaActorResolver actors;

    @GetMapping
    public String show(@RequestParam(required = false) Long projectId, Authentication authentication, Model model) {
        model.addAttribute("canEditBilling", actors.requireFinanceLevel(authentication) == 1);
        var project = loadProjects(model, projectId);
        BillingForm form = project.flatMap(p -> master.find(p.departmentId(), projectId))
                .map(d -> new BillingForm(projectId, d.billName(), d.tan(), d.gstin(), d.billingAddress()))
                .orElseGet(() -> new BillingForm(project.isPresent() ? projectId : null, null, null, null, null));
        model.addAttribute("billing", form);
        return render(model, form.projectId());
    }

    @GetMapping("/records")
    public String records(@RequestParam(required = false) Long projectId,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication, Model model) {
        model.addAttribute("canEditBilling", actors.requireFinanceLevel(authentication) == 1);
        int pageSize = size < 1 ? 10 : Math.min(size, 100);
        String term = q == null ? "" : q.trim();
        String needle = term.toLowerCase(java.util.Locale.ROOT);
        var rows = master.revisions(null).stream()
                .filter(r -> needle.isEmpty() || java.util.stream.Stream.of(r.projectName(), r.departmentName(),
                        r.billName(), r.billingAddress(), r.tan(), r.gstin(), String.valueOf(r.projectId()))
                        .anyMatch(v -> v != null && v.toLowerCase(java.util.Locale.ROOT).contains(needle)))
                .toList();
        int totalPages = Math.max(1, (rows.size() + pageSize - 1) / pageSize);
        int pageIndex = Math.min(Math.max(page, 0), totalPages - 1);
        int from = Math.min(pageIndex * pageSize, rows.size());
        var content = rows.subList(from, Math.min(from + pageSize, rows.size()));
        model.addAttribute("recordPage", new org.springframework.data.domain.PageImpl<>(content,
                org.springframework.data.domain.PageRequest.of(pageIndex, pageSize), rows.size()));
        model.addAttribute("projectId", projectId);
        model.addAttribute("q", term);
        model.addAttribute("pageSize", pageSize);
        return RECORDS_VIEW;
    }

    @PostMapping
    public String save(@Valid @ModelAttribute("billing") BillingForm form, BindingResult errors,
            Authentication authentication, Model model, RedirectAttributes redirect) {
        actors.requireLevelOne(authentication);
        model.addAttribute("canEditBilling", true);
        if (errors.hasErrors()) {
            return render(model, form.projectId());
        }
        if (!master.save(form.projectId(),
                new BillingDetails(form.gstin(), form.billingAddress(), form.billName(), form.tan()), authentication.getName())) {
            errors.rejectValue("projectId", "project.invalid", "Select a valid active project.");
            return render(model, form.projectId());
        }
        redirect.addAttribute("projectId", form.projectId());
        redirect.addFlashAttribute("successMessage", "Department billing details saved.");
        return "redirect:" + PATH;
    }

    private java.util.Optional<DepartmentBillingMaster.Project> loadProjects(Model model, Long projectId) {
        var projects = master.projects();
        model.addAttribute("projects", projects);
        var selected = projects.stream().filter(p -> projectId != null && p.id() == projectId).findFirst();
        selected.ifPresent(p -> model.addAttribute("mappedDepartment", p.departmentName()));
        return selected;
    }

    private String render(Model model, Long projectId) {
        if (!model.containsAttribute("projects")) {
            loadProjects(model, projectId);
        }
        return VIEW;
    }

    public record BillingForm(
            @NotNull(message = "Select a project.") Long projectId,
            @NotBlank(message = "Enter the department bill name.") @Size(max = 200) String billName,
            @Pattern(regexp = "(?i)(?:[A-Z]{4}[0-9]{5}[A-Z])?",
                    message = "Enter a valid TAN, for example ABCD12345E.") String tan,
            @Size(max = 15, message = "GSTIN must be 15 characters or fewer.") String gstin,
            @NotBlank(message = "Enter the billing address.")
            @Size(max = 2000, message = "Billing address must be 2,000 characters or fewer.") String billingAddress) { }
}
