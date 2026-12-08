package com.maharecruitment.gov.in.payroll.web;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.auth.entity.Role;
import com.maharecruitment.gov.in.auth.repository.RoleRepository;
import com.maharecruitment.gov.in.payroll.entity.RolePermission;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/** Roles and permissions matrix: which role may do what in payroll. ROLE_ADMIN always has everything. */
@Controller
@RequestMapping("/payroll/permissions")
public class PayrollPermissionController {

    private final PayrollAccessService access;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository permissionRepository;

    public PayrollPermissionController(PayrollAccessService access, RoleRepository roleRepository,
            RolePermissionRepository permissionRepository) {
        this.access = access;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
    }

    public record RoleRow(Long roleId, String roleName, Set<String> granted, boolean locked) {
    }

    @GetMapping
    public String view(Authentication authentication, Model model) {
        model.addAttribute("payrollTab", "permissions");
        model.addAttribute("permissions", PayrollPermission.values());
        if (!access.has(authentication, PayrollPermission.PERMISSION_MANAGE)) {
            // explain instead of failing with a bare access-denied page
            model.addAttribute("noAccess", true);
            model.addAttribute("roles", List.of());
            return "payroll/permissions";
        }
        List<RoleRow> rows = new ArrayList<>();
        Map<String, Set<String>> byRole = permissionRepository.findAll().stream()
                .collect(Collectors.groupingBy(RolePermission::getRoleName,
                        Collectors.mapping(RolePermission::getPermission, Collectors.toSet())));
        for (Role role : roleRepository.findAllByOrderByNameAsc()) {
            boolean admin = (PayrollAccessService.ROLE_ADMIN.equalsIgnoreCase(role.getName())
                    || PayrollAccessService.ROLE_MAHAIT_ADMIN.equalsIgnoreCase(role.getName()));
            rows.add(new RoleRow(role.getId(), role.getName(),
                    admin ? Set.of(PayrollPermission.values()).stream().map(Enum::name).collect(Collectors.toSet())
                            : byRole.getOrDefault(role.getName(), Set.of()),
                    admin));
        }
        model.addAttribute("roles", rows);
        model.addAttribute("permissions", PayrollPermission.values());
        model.addAttribute("payrollTab", "permissions");
        return "payroll/permissions";
    }

    @PostMapping
    @Transactional
    public String save(@RequestParam Map<String, String> params, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.PERMISSION_MANAGE);
        Set<String> valid = new HashSet<>();
        for (PayrollPermission permission : PayrollPermission.values()) {
            valid.add(permission.name());
        }
        for (Role role : roleRepository.findAllByOrderByNameAsc()) {
            if ((PayrollAccessService.ROLE_ADMIN.equalsIgnoreCase(role.getName())
                    || PayrollAccessService.ROLE_MAHAIT_ADMIN.equalsIgnoreCase(role.getName()))) {
                continue;
            }
            permissionRepository.deleteByRoleName(role.getName());
            permissionRepository.flush();
            for (String permission : valid) {
                if (params.containsKey("p_" + role.getId() + "_" + permission)) {
                    RolePermission granted = new RolePermission();
                    granted.setRoleName(role.getName());
                    granted.setPermission(permission);
                    permissionRepository.save(granted);
                }
            }
        }
        redirectAttributes.addFlashAttribute("successMessage",
                "Permissions saved. They apply from the next request of each user.");
        return "redirect:/payroll/permissions";
    }
}
