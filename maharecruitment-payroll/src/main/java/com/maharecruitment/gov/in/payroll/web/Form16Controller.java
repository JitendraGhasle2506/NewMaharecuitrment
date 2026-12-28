package com.maharecruitment.gov.in.payroll.web;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.maharecruitment.gov.in.auth.repository.UserRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.service.Form16Service;
import com.maharecruitment.gov.in.payroll.service.IncomeTaxService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;
import com.maharecruitment.gov.in.recruitment.repository.EmployeeRepository;

/**
 * Form 16 Part A and Part B. Payroll (FORM16_MANAGE) opens any employee's certificate, provisional ones included; an
 * employee (FORM16_VIEW_SELF) opens only their own, and only once the year's bills are final.
 */
@Controller
@RequestMapping("/payroll")
public class Form16Controller {

    private final PayrollAccessService access;
    private final Form16Service service;
    private final PayrollEmployeeRepository payrollEmployees;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;

    public Form16Controller(PayrollAccessService access, Form16Service service, PayrollEmployeeRepository payrollEmployees,
            UserRepository userRepository, EmployeeRepository employeeRepository) {
        this.access = access;
        this.service = service;
        this.payrollEmployees = payrollEmployees;
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
    }

    /** Employees of the year with a link to each certificate. */
    @GetMapping("/form16")
    public String list(@RequestParam(name = "fy", required = false) String fy,
            @RequestParam(name = "q", required = false) String q, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.FORM16_MANAGE);
        String year;
        try {
            year = IncomeTaxForm.financialYear(fy);
        } catch (IllegalArgumentException ex) {
            year = IncomeTaxForm.financialYear(null);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        int start = IncomeTaxService.startYearOf(year);
        LocalDate from = LocalDate.of(start, 4, 1);
        LocalDate to = LocalDate.of(start + 1, 3, 31);
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<EmployeeEntity> employees = payrollEmployees.findAllMahait().stream()
                .filter(e -> e.getJoiningDate() == null || !e.getJoiningDate().isAfter(to))
                .filter(e -> e.getResignationDate() == null || !e.getResignationDate().isBefore(from))
                .filter(e -> needle.isEmpty() || (e.getFullName() != null && e.getFullName().toLowerCase(Locale.ROOT).contains(needle))
                        || (e.getEmployeeCode() != null && e.getEmployeeCode().toLowerCase(Locale.ROOT).contains(needle)))
                .toList();
        model.addAttribute("fy", year);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("employees", employees);
        model.addAttribute("deductor", service.deductor());
        model.addAttribute("payrollTab", "form16");
        return "payroll/form16-list";
    }

    @GetMapping("/form16/{employeeId}")
    public String certificate(@PathVariable("employeeId") Long employeeId,
            @RequestParam(name = "fy", required = false) String fy, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.FORM16_MANAGE);
        EmployeeEntity employee = payrollEmployees.findById(employeeId).filter(Form16Controller::isMahait)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        return render(employee, fy, false, model);
    }

    @GetMapping("/my-form16")
    public String mine(@RequestParam(name = "fy", required = false) String fy, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.FORM16_VIEW_SELF);
        Optional<EmployeeEntity> employee = userRepository.findByEmailIgnoreCase(authentication.getName())
                .flatMap(user -> employeeRepository.findByUser_Id(user.getId())).filter(Form16Controller::isMahait);
        if (employee.isEmpty()) {
            throw new AccessDeniedException("No MAHAIT employee is linked to this login");
        }
        return render(employee.get(), fy, true, model);
    }

    private String render(EmployeeEntity employee, String fy, boolean self, Model model) {
        String year;
        try {
            year = IncomeTaxForm.financialYear(fy);
        } catch (IllegalArgumentException ex) {
            year = IncomeTaxForm.financialYear(null);
            model.addAttribute("errorMessage", ex.getMessage());
        }
        model.addAttribute("fy", year);
        model.addAttribute("self", self);
        model.addAttribute("employeeId", employee.getEmployeeId());
        try {
            Form16Service.Form16 form = service.build(employee, year);
            if (self && form.provisional()) {
                model.addAttribute("errorMessage", "Your Form 16 for " + year
                        + " is not ready: it is issued after the financial year ends and payroll has approved the year's bills.");
            } else {
                model.addAttribute("form", form);
            }
        } catch (IllegalStateException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        model.addAttribute("payrollTab", "form16");
        return "payroll/form16";
    }

    private static boolean isMahait(EmployeeEntity e) {
        return "MAHAIT".equalsIgnoreCase(e.getRecruitmentType() == null ? "" : e.getRecruitmentType().trim());
    }
}
