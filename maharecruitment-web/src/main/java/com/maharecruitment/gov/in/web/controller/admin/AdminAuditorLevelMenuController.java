package com.maharecruitment.gov.in.web.controller.admin;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.entity.Role;
import com.maharecruitment.gov.in.auth.service.RoleLevelMenuMappingService;
import com.maharecruitment.gov.in.auth.service.RoleManagementService;
import com.maharecruitment.gov.in.auth.service.RoleMenuMappingService;

/** Maps menus to the Auditor role per level (Level 1 = highest). */
@Controller
@RequestMapping("/admin/auditor-level-menus")
public class AdminAuditorLevelMenuController {

    private final RoleManagementService roleManagementService;
    private final RoleMenuMappingService roleMenuMappingService;
    private final RoleLevelMenuMappingService roleLevelMenuMappingService;

    public AdminAuditorLevelMenuController(RoleManagementService roleManagementService,
            RoleMenuMappingService roleMenuMappingService,
            RoleLevelMenuMappingService roleLevelMenuMappingService) {
        this.roleManagementService = roleManagementService;
        this.roleMenuMappingService = roleMenuMappingService;
        this.roleLevelMenuMappingService = roleLevelMenuMappingService;
    }

    @GetMapping
    public String form(@RequestParam(name = "level", defaultValue = "1") int level, Model model,
            RedirectAttributes redirectAttributes) {
        Role auditor = findAuditorRole();
        if (auditor == null) {
            redirectAttributes.addFlashAttribute("errorMessage", "Role " + RoleLevels.AUDITOR_ROLE + " not found.");
            return "redirect:/admin/role-menu-mappings";
        }
        int selectedLevel = RoleLevels.isValidLevel(level) ? level : 1;
        model.addAttribute("role", auditor);
        model.addAttribute("levels", roleLevelMenuMappingService.getLevels());
        model.addAttribute("selectedLevel", selectedLevel);
        model.addAttribute("availableMenus", roleMenuMappingService.getAllMenus());
        model.addAttribute("selectedMenuIds", roleLevelMenuMappingService.getMenuIds(auditor.getId(), selectedLevel));
        return "admin/auditor-level-menus/form";
    }

    @PostMapping
    public String save(@RequestParam("level") int level,
            @RequestParam(name = "menuIds", required = false) List<Long> menuIds,
            RedirectAttributes redirectAttributes) {
        Role auditor = findAuditorRole();
        try {
            if (auditor == null) {
                throw new IllegalArgumentException("Role " + RoleLevels.AUDITOR_ROLE + " not found.");
            }
            roleLevelMenuMappingService.replaceMappings(auditor.getId(), level, menuIds);
            redirectAttributes.addFlashAttribute("successMessage", "Level " + level + " menus saved.");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/admin/auditor-level-menus?level=" + level;
    }

    private Role findAuditorRole() {
        return roleManagementService.getAll().stream()
                .filter(role -> RoleLevels.isLevelBased(role.getName()))
                .findFirst().orElse(null);
    }
}
