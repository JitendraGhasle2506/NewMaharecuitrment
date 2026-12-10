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

import com.maharecruitment.gov.in.payroll.entity.BillGroup;
import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.service.BillGroupService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Bill groups (Regular, Supplementary, Arrears, ...) and the employees HR puts in each of them. */
@Controller
@RequestMapping("/payroll/bill-groups")
public class BillGroupController {

    private final PayrollAccessService access;
    private final BillGroupService service;

    public BillGroupController(PayrollAccessService access, BillGroupService service) {
        this.access = access;
        this.service = service;
    }

    @GetMapping
    public String list(@RequestParam(name = "edit", required = false) Long editId, Authentication authentication,
            Model model) {
        requireView(authentication);
        model.addAttribute("groups", service.groups());
        model.addAttribute("counts", service.currentMemberCounts());
        model.addAttribute("types", BillType.values());
        model.addAttribute("editing", editId == null ? null : service.require(editId));
        model.addAttribute("canManage", access.has(authentication, PayrollPermission.BILL_GROUP_MANAGE));
        model.addAttribute("payrollTab", "bill-groups");
        return "payroll/bill-groups";
    }

    @PostMapping
    public String save(@RequestParam(name = "id", required = false) Long id, @RequestParam("name") String name,
            @RequestParam("billType") String billType,
            @RequestParam(name = "description", required = false) String description, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.BILL_GROUP_MANAGE);
        try {
            BillGroup group = service.save(id, name, BillType.valueOf(billType), description, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Bill group " + group.getName() + " saved.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/bill-groups";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable("id") Long id, Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.BILL_GROUP_MANAGE);
        try {
            BillGroup group = service.toggle(id, authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    "Bill group " + group.getName() + (group.isActive() ? " activated." : " deactivated."));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/bill-groups";
    }

    @GetMapping("/{id}")
    public String members(@PathVariable("id") Long id, Authentication authentication, Model model) {
        requireView(authentication);
        BillGroup group = service.require(id);
        model.addAttribute("group", group);
        model.addAttribute("members", service.members(id));
        model.addAttribute("audit", service.audit(id));
        model.addAttribute("employees", service.eligibleEmployees());
        model.addAttribute("currentIds", service.currentMemberIds(id));
        model.addAttribute("today", LocalDate.now().withDayOfMonth(1).toString());
        model.addAttribute("canManage", access.has(authentication, PayrollPermission.BILL_GROUP_MANAGE));
        model.addAttribute("payrollTab", "bill-groups");
        return "payroll/bill-group-members";
    }

    @PostMapping("/{id}/sync")
    public String sync(@PathVariable("id") Long id,
            @RequestParam(name = "listedIds", required = false) List<Long> listedIds,
            @RequestParam(name = "employeeIds", required = false) List<Long> employeeIds,
            @RequestParam("attachFrom") String attachFrom, @RequestParam("detachFrom") String detachFrom,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.BILL_GROUP_MANAGE);
        try {
            BillGroupService.SyncResult result = service.sync(id, listedIds, employeeIds, parse(attachFrom),
                    parse(detachFrom), authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage",
                    result.attached() + " attached, " + result.detached() + " detached.");
            if (!result.skipped().isEmpty()) {
                redirectAttributes.addFlashAttribute("skippedMessage", result.skipped().size()
                        + " employee(s) were not attached: you asked to attach them from " + parse(attachFrom)
                        + ", but each already has a membership in this group that covers that date (period shown in the list)."
                        + " They stay in the group as they are. To change the period: (1) to continue after their 'to' date,"
                        + " attach them again from the day after it, e.g. the 1st of the next month; (2) to end them earlier or"
                        + " move the period, untick them and Save (detach from a date), then attach again from the date you want.");
                redirectAttributes.addFlashAttribute("skippedList", result.skipped());
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/bill-groups/" + id;
    }

    @PostMapping("/{id}/members")
    public String addMembers(@PathVariable("id") Long id,
            @RequestParam(name = "employeeIds", required = false) List<Long> employeeIds,
            @RequestParam("effectiveFrom") String effectiveFrom,
            @RequestParam(name = "effectiveTo", required = false) String effectiveTo,
            @RequestParam(name = "remarks", required = false) String remarks, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.BILL_GROUP_MANAGE);
        try {
            BillGroupService.AddResult result = service.addMembers(id, employeeIds, parse(effectiveFrom),
                    parse(effectiveTo), remarks, authentication.getName());
            if (result.added() > 0) {
                redirectAttributes.addFlashAttribute("successMessage", result.added() + " employee(s) added.");
            }
            if (!result.skipped().isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "Not added: " + String.join("; ", result.skipped()));
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/bill-groups/" + id;
    }

    @PostMapping("/{id}/members/remove-selected")
    public String removeSelected(@PathVariable("id") Long id,
            @RequestParam(name = "memberIds", required = false) List<Long> memberIds,
            @RequestParam(name = "removeFrom", required = false) String removeFrom, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.BILL_GROUP_MANAGE);
        if (memberIds == null || memberIds.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Tick at least one employee to remove.");
            return "redirect:/payroll/bill-groups/" + id;
        }
        try {
            int removed = service.removeMembers(id, memberIds, parse(removeFrom), authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", removed + " employee(s) removed from the group.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/bill-groups/" + id;
    }

    @PostMapping("/{id}/members/{memberId}/remove")
    public String remove(@PathVariable("id") Long id, @PathVariable("memberId") Long memberId,
            @RequestParam(name = "removeFrom", required = false) String removeFrom, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.BILL_GROUP_MANAGE);
        try {
            service.removeMember(id, memberId, parse(removeFrom), authentication.getName());
            redirectAttributes.addFlashAttribute("successMessage", "Employee removed from the group.");
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/payroll/bill-groups/" + id;
    }

    private void requireView(Authentication authentication) {
        if (!access.hasAny(authentication, PayrollPermission.BILL_GROUP_MANAGE, PayrollPermission.MASTER_VIEW)) {
            throw new org.springframework.security.access.AccessDeniedException("Payroll permission BILL_GROUP_MANAGE is required");
        }
    }

    private static LocalDate parse(String value) {
        try {
            return value == null || value.isBlank() ? null : LocalDate.parse(value.trim());
        } catch (java.time.format.DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid date " + value);
        }
    }
}
