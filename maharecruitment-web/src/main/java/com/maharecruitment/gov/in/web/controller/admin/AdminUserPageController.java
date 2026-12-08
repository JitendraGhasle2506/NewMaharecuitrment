package com.maharecruitment.gov.in.web.controller.admin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.auth.constant.RoleLevels;
import com.maharecruitment.gov.in.auth.dto.UserUpsertRequest;
import com.maharecruitment.gov.in.auth.entity.User;
import com.maharecruitment.gov.in.auth.repository.DepartmentRegistrationRepository;
import com.maharecruitment.gov.in.auth.service.RoleLevelMenuMappingService;
import com.maharecruitment.gov.in.auth.service.RoleManagementService;
import com.maharecruitment.gov.in.auth.service.UserAffiliationService;
import com.maharecruitment.gov.in.auth.service.UserManagementService;
import com.maharecruitment.gov.in.web.dto.admin.UserForm;
import com.maharecruitment.gov.in.master.repository.AgencyMasterRepository;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/admin/users")
public class AdminUserPageController {

    private static final Logger log = LoggerFactory.getLogger(AdminUserPageController.class);
    private static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 25, 50, 100);
    private static final String ROLE_DEPARTMENT = "ROLE_DEPARTMENT";
    private static final String ROLE_AGENCY = "ROLE_AGENCY";

    private final UserManagementService userManagementService;
    private final RoleManagementService roleManagementService;
    private final DepartmentRegistrationRepository departmentRegistrationRepository;
    private final AgencyMasterRepository agencyMasterRepository;
    private final UserAffiliationService userAffiliationService;
    private final RoleLevelMenuMappingService roleLevelMenuMappingService;

    public AdminUserPageController(
            UserManagementService userManagementService,
            RoleManagementService roleManagementService,
            DepartmentRegistrationRepository departmentRegistrationRepository,
            AgencyMasterRepository agencyMasterRepository,
            UserAffiliationService userAffiliationService,
            RoleLevelMenuMappingService roleLevelMenuMappingService) {
        this.userManagementService = userManagementService;
        this.roleManagementService = roleManagementService;
        this.departmentRegistrationRepository = departmentRegistrationRepository;
        this.agencyMasterRepository = agencyMasterRepository;
        this.userAffiliationService = userAffiliationService;
        this.roleLevelMenuMappingService = roleLevelMenuMappingService;
    }

    @GetMapping
    public String list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(name = "search", required = false) String search,
            Model model) {
        int normalizedSize = normalizePageSize(size);
        Pageable pageable = PageRequest.of(Math.max(page, 0), normalizedSize,
                Sort.by(Sort.Direction.ASC, "name"));
        String normalizedSearch = normalizeSearch(search);
        Page<User> users = userManagementService.getAll(normalizedSearch, pageable);
        if (users.getTotalPages() > 0 && page >= users.getTotalPages()) {
            pageable = PageRequest.of(users.getTotalPages() - 1, normalizedSize,
                    Sort.by(Sort.Direction.ASC, "name"));
            users = userManagementService.getAll(normalizedSearch, pageable);
        }
        model.addAttribute("users", users);
        model.addAttribute("searchTerm", normalizedSearch == null ? "" : normalizedSearch);
        model.addAttribute("pageSize", users.getSize());
        return "admin/users/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        UserForm form = new UserForm();
        populateForm(model, form, null);
        return "admin/users/form";
    }

    @GetMapping("/{userId}/edit")
    public String editForm(@PathVariable Long userId, Model model, RedirectAttributes redirectAttributes) {
        try {
            User user = userManagementService.getById(userId);
            UserForm form = toForm(user);
            populateForm(model, form, userId);
            return "admin/users/form";
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/admin/users";
        }
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("userForm") UserForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        Set<String> selectedRoleNames = resolveSelectedRoleNames(form);
        normalizeAffiliationSelection(form, selectedRoleNames);
        validateRoleSelection(form, bindingResult);
        validateExclusiveRoleSelection(selectedRoleNames, bindingResult);
        validateAffiliationSelection(form, bindingResult);
        normalizeAuditorLevel(form, selectedRoleNames, bindingResult);
        if (form.getPassword() == null || form.getPassword().isBlank()) {
            bindingResult.rejectValue("password", "user.password", "Password is required.");
        }

        if (bindingResult.hasErrors()) {
            clearSensitiveFields(form);
            populateForm(model, form, null);
            return "admin/users/form";
        }

        try {
            User created = userManagementService.create(toRequest(form));
            redirectAttributes.addFlashAttribute("successMessage", "User created: " + created.getEmail());
            return "redirect:/admin/users";
        } catch (RuntimeException ex) {
            log.error("User create failed", ex);
            model.addAttribute("errorMessage", ex.getMessage());
            clearSensitiveFields(form);
            populateForm(model, form, null);
            return "admin/users/form";
        }
    }

    @PostMapping("/{userId}")
    public String update(
            @PathVariable Long userId,
            @Valid @ModelAttribute("userForm") UserForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        Set<String> selectedRoleNames = resolveSelectedRoleNames(form);
        normalizeAffiliationSelection(form, selectedRoleNames);
        validateRoleSelection(form, bindingResult);
        validateExclusiveRoleSelection(selectedRoleNames, bindingResult);
        validateAffiliationSelection(form, bindingResult);
        normalizeAuditorLevel(form, selectedRoleNames, bindingResult);
        if (bindingResult.hasErrors()) {
            clearSensitiveFields(form);
            populateForm(model, form, userId);
            return "admin/users/form";
        }

        try {
            User updated = userManagementService.update(userId, toRequest(form));
            redirectAttributes.addFlashAttribute("successMessage", "User updated: " + updated.getEmail());
            return "redirect:/admin/users";
        } catch (RuntimeException ex) {
            log.error("User update failed for id={}", userId, ex);
            model.addAttribute("errorMessage", ex.getMessage());
            clearSensitiveFields(form);
            populateForm(model, form, userId);
            return "admin/users/form";
        }
    }

    @PostMapping("/{userId}/delete")
    public String delete(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(name = "search", required = false) String search,
            RedirectAttributes redirectAttributes) {
        try {
            userManagementService.delete(userId);
            redirectAttributes.addFlashAttribute("successMessage", "User deactivated successfully");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        redirectAttributes.addAttribute("page", Math.max(page, 0));
        redirectAttributes.addAttribute("size", normalizePageSize(size));
        if (StringUtils.hasText(search)) {
            redirectAttributes.addAttribute("search", search.trim());
        }
        return "redirect:/admin/users";
    }

    private void populateForm(Model model, UserForm form, Long userId) {
        model.addAttribute("userForm", form);
        model.addAttribute("userId", userId);
        model.addAttribute("isEdit", userId != null);
        model.addAttribute("availableRoles", roleManagementService.getAll());
        model.addAttribute("departmentRoleName", ROLE_DEPARTMENT);
        model.addAttribute("agencyRoleName", ROLE_AGENCY);
        model.addAttribute("auditorRoleName", RoleLevels.AUDITOR_ROLE);
        model.addAttribute("auditorLevels", roleLevelMenuMappingService.getLevels());
        model.addAttribute("departments", departmentRegistrationRepository.findAll(
                Sort.by(Sort.Direction.ASC, "departmentName")));
        model.addAttribute("agencies", agencyMasterRepository.findAll(
                Sort.by(Sort.Direction.ASC, "agencyName")));
    }

    private UserUpsertRequest toRequest(UserForm form) {
        UserUpsertRequest request = new UserUpsertRequest();
        request.setName(form.getName());
        request.setEmail(form.getEmail());
        request.setMobileNo(form.getMobileNo());
        request.setPassword(form.getPassword());
        request.setDepartmentRegistrationId(form.getDepartmentRegistrationId());
        request.setAgencyId(form.getAgencyId());
        request.setAuditorLevel(form.getAuditorLevel());
        request.setRoleIds(form.getRoleIds() == null ? List.of() : new ArrayList<>(form.getRoleIds()));
        return request;
    }

    private UserForm toForm(User user) {
        UserForm form = new UserForm();
        form.setName(user.getName());
        form.setEmail(user.getEmail());
        form.setMobileNo(user.getMobileNo());
        var affiliation = userAffiliationService.getAffiliation(user);
        form.setDepartmentRegistrationId(affiliation.getDepartmentRegistrationId());
        form.setAgencyId(affiliation.getAgencyId());
        form.setAuditorLevel(user.getAuditorLevel());
        form.setRoleIds(user.getRoleIds());
        return form;
    }

    private void validateRoleSelection(UserForm form, BindingResult bindingResult) {
        if (form.getRoleIds() == null || form.getRoleIds().isEmpty()) {
            bindingResult.rejectValue("roleIds", "user.roles", "At least one role is required.");
        }
    }

    private void validateExclusiveRoleSelection(Set<String> selectedRoleNames, BindingResult bindingResult) {
        boolean hasExclusiveRole = selectedRoleNames.contains(ROLE_DEPARTMENT)
                || selectedRoleNames.contains(ROLE_AGENCY);
        if (hasExclusiveRole && selectedRoleNames.size() > 1) {
            bindingResult.rejectValue(
                    "roleIds",
                    "user.roles.exclusive",
                    "Agency and Department users can have only one role.");
        }
    }

    private void validateAffiliationSelection(UserForm form, BindingResult bindingResult) {
        Long departmentRegistrationId = form.getDepartmentRegistrationId();
        if (departmentRegistrationId != null && !departmentRegistrationRepository.existsById(departmentRegistrationId)) {
            bindingResult.rejectValue(
                    "departmentRegistrationId",
                    "user.departmentRegistrationId",
                    "Selected department is not registered.");
        }

        Long agencyId = form.getAgencyId();
        if (agencyId != null && !agencyMasterRepository.existsById(agencyId)) {
            bindingResult.rejectValue("agencyId", "user.agencyId", "Selected agency is not registered.");
        }
    }

    private void normalizeAuditorLevel(UserForm form, Set<String> selectedRoleNames, BindingResult bindingResult) {
        if (!selectedRoleNames.contains(RoleLevels.AUDITOR_ROLE)) {
            form.setAuditorLevel(null);
        } else if (!RoleLevels.isValidLevel(form.getAuditorLevel())) {
            bindingResult.rejectValue("auditorLevel", "user.auditorLevel",
                    "Select the auditor level (1 is the highest).");
        }
    }

    private void normalizeAffiliationSelection(UserForm form, Set<String> selectedRoleNames) {
        if (!selectedRoleNames.contains(ROLE_DEPARTMENT)) {
            form.setDepartmentRegistrationId(null);
        }

        if (!selectedRoleNames.contains(ROLE_AGENCY)) {
            form.setAgencyId(null);
        }
    }

    private Set<String> resolveSelectedRoleNames(UserForm form) {
        if (form.getRoleIds() == null || form.getRoleIds().isEmpty()) {
            return Set.of();
        }

        Set<Long> selectedRoleIds = new HashSet<>(form.getRoleIds());
        return roleManagementService.getAll().stream()
                .filter(role -> selectedRoleIds.contains(role.getId()))
                .map(role -> role.getName().toUpperCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    private void clearSensitiveFields(UserForm form) {
        form.setPassword(null);
    }

    private String normalizeSearch(String search) {
        return StringUtils.hasText(search) ? search.trim() : null;
    }

    private int normalizePageSize(int size) {
        return ALLOWED_PAGE_SIZES.contains(size) ? size : 10;
    }
}
