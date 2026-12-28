package com.maharecruitment.gov.in.payroll.web;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxDeclaration;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.TaxDeclarationService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** Screen 2: employee tax declaration. */
@Controller
@RequestMapping("/payroll/income-tax/declarations")
public class IncomeTaxDeclarationController {

    private final PayrollAccessService access;
    private final TaxDeclarationService service;
    private final IncomeTaxService taxService;
    private final PayrollEmployeeRepository employeeRepository;

    public IncomeTaxDeclarationController(PayrollAccessService access, TaxDeclarationService service,
            IncomeTaxService taxService, PayrollEmployeeRepository employeeRepository) {
        this.access = access;
        this.service = service;
        this.taxService = taxService;
        this.employeeRepository = employeeRepository;
    }

    @GetMapping
    public String page(@RequestParam(name = "fy", required = false) String fy,
            @RequestParam(name = "employeeId", required = false) Long employeeId,
            @RequestParam(name = "q", required = false) String q, Authentication authentication, Model model) {
        access.requireAny(authentication, PayrollPermission.TAX_VIEW, PayrollPermission.TAX_CONFIG_MANAGE, PayrollPermission.TAX_DECLARATION_MANAGE);
        String year = IncomeTaxForm.financialYear(fy);
        List<EmployeeEntity> all = employeeRepository.findActiveMahait();
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<EmployeeEntity> matches = needle.isEmpty() ? all : all.stream()
                .filter(e -> (e.getFullName() != null && e.getFullName().toLowerCase(Locale.ROOT).contains(needle))
                        || (e.getEmployeeCode() != null && e.getEmployeeCode().toLowerCase(Locale.ROOT).contains(needle)))
                .toList();
        Map<Long, EmployeeEntity> byId = new HashMap<>();
        all.forEach(e -> byId.put(e.getEmployeeId(), e));

        model.addAttribute("fy", year);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("employees", matches);
        model.addAttribute("regimes", service.regimes(year));
        model.addAttribute("declarations", service.forYear(year));
        model.addAttribute("names", byId);
        if (employeeId != null) {
            EmployeeEntity employee = byId.get(employeeId);
            if (employee == null) {
                model.addAttribute("errorMessage", "Employee not found or not an active MAHAIT employee");
            } else {
                model.addAttribute("employee", employee);
                model.addAttribute("declaration", taxService.declaration(employeeId, year).orElse(null));
            }
        }
        model.addAttribute("canManage", access.has(authentication, PayrollPermission.TAX_DECLARATION_MANAGE));
        model.addAttribute("payrollTab", "income-tax-declaration");
        return IncomeTaxForm.VIEW_DECLARATION;
    }

    @PostMapping
    public String save(@RequestParam("employeeId") Long employeeId, @RequestParam("fy") String fy,
            @RequestParam("regime") String regime,
            @RequestParam(name = "nonResident", required = false) String nonResident,
            @RequestParam(name = "previousEmployerSalary", required = false) String previousEmployerSalary,
            @RequestParam(name = "previousEmployerTds", required = false) String previousEmployerTds,
            @RequestParam(name = "otherIncome", required = false) String otherIncome,
            @RequestParam(name = "deductions", required = false) String deductions,
            @RequestParam(name = "remarks", required = false) String remarks,
            @RequestParam(name = "action", defaultValue = "draft") String action, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_DECLARATION_MANAGE);
        boolean submit = "submit".equals(action);
        try {
            service.save(employeeId, fy, regime, nonResident == null,
                    IncomeTaxForm.decimalOrZero(previousEmployerSalary, "Previous employer salary"),
                    IncomeTaxForm.decimalOrZero(previousEmployerTds, "Previous employer TDS"),
                    IncomeTaxForm.decimalOrZero(otherIncome, "Other income"),
                    IncomeTaxForm.decimalOrZero(deductions, "Eligible deductions"), remarks, submit,
                    authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    submit ? "Declaration submitted. It is used from the next bill." : "Declaration saved as a draft. "
                            + "A draft is not used for tax until it is submitted.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/income-tax/declarations?fy=" + fy + "&employeeId=" + employeeId;
    }

    @PostMapping("/{id}/verify")
    public String verify(@PathVariable("id") Long id, @RequestParam("fy") String fy, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.TAX_DECLARATION_MANAGE);
        try {
            EmployeeTaxDeclaration declaration = service.verify(id, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Declaration verified");
            return "redirect:/payroll/income-tax/declarations?fy=" + fy + "&employeeId=" + declaration.getEmployeeId();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/payroll/income-tax/declarations?fy=" + fy;
        }
    }
}
