package com.maharecruitment.gov.in.web.controller.master;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.master.dto.ManpowerDesignationMasterResponse;
import com.maharecruitment.gov.in.master.dto.ManpowerDesignationRateRequest;
import com.maharecruitment.gov.in.master.dto.ManpowerDesignationRateResponse;
import com.maharecruitment.gov.in.master.dto.ResourceLevelRefResponse;
import com.maharecruitment.gov.in.master.service.ManpowerDesignationMasterService;
import com.maharecruitment.gov.in.master.service.ManpowerDesignationRateService;

import jakarta.validation.Valid;

@Controller
@RequestMapping("/master/designation-rates")
public class DesignationRatePageController {

    private static final Logger log = LoggerFactory.getLogger(DesignationRatePageController.class);

    private final ManpowerDesignationRateService rateService;
    private final ManpowerDesignationMasterService designationService;

    public DesignationRatePageController(
            ManpowerDesignationRateService rateService,
            ManpowerDesignationMasterService designationService) {
        this.rateService = rateService;
        this.designationService = designationService;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) Long designationId,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Model model) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<ManpowerDesignationRateResponse> rates = rateService.getAll(designationId, includeInactive, pageable);
        List<ManpowerDesignationMasterResponse> designations = getDesignations(true);
        Map<Long, ManpowerDesignationMasterResponse> designationMap = designations.stream().collect(Collectors.toMap(
                ManpowerDesignationMasterResponse::getDesignationId,
                designation -> designation,
                (first, second) -> first));

        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        model.addAttribute("canConfigureGr", authentication != null && authentication.getAuthorities().stream()
                .anyMatch(role -> "ROLE_ADMIN".equals(role.getAuthority())));
        model.addAttribute("rates", rates);
        model.addAttribute("designationId", designationId);
        model.addAttribute("includeInactive", includeInactive);
        model.addAttribute("availableDesignations", designations);
        model.addAttribute("designationMap", designationMap);
        return "master/designation-rates/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        ManpowerDesignationRateRequest form = new ManpowerDesignationRateRequest();
        populateForm(model, form, null);
        return "master/designation-rates/form";
    }

    @GetMapping("/{rateId}/edit")
    public String editForm(@PathVariable Long rateId, Model model, RedirectAttributes redirectAttributes) {
        try {
            ManpowerDesignationRateResponse existing = rateService.getById(rateId, true);
            ManpowerDesignationRateRequest form = new ManpowerDesignationRateRequest();
            form.setDesignationId(existing.getDesignationId());
            form.setLevelCode(existing.getLevelCode());
            form.setGrossMonthlyCtc(existing.getGrossMonthlyCtc());
            form.setEffectiveFrom(existing.getEffectiveFrom());
            form.setEffectiveTo(existing.getEffectiveTo());
            form.setActiveFlag(existing.getActiveFlag());

            populateForm(model, form, rateId);
            return "master/designation-rates/form";
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:/master/designation-rates";
        }
    }

    @GetMapping("/designations/{designationId}/levels")
    @ResponseBody
    public ResponseEntity<List<ResourceLevelRefResponse>> levelsByDesignation(@PathVariable Long designationId) {
        return ResponseEntity.ok(resolveMappedLevels(designationId));
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("designationRateForm") ManpowerDesignationRateRequest form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateForm(model, form, null);
            return "master/designation-rates/form";
        }

        try {
            rateService.create(form);
            redirectAttributes.addFlashAttribute("successMessage", "Designation rate created successfully");
            return "redirect:/master/designation-rates";
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateForm(model, form, null);
            return "master/designation-rates/form";
        }
    }

    @PostMapping("/{rateId}")
    public String update(
            @PathVariable Long rateId,
            @Valid @ModelAttribute("designationRateForm") ManpowerDesignationRateRequest form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            populateForm(model, form, rateId);
            return "master/designation-rates/form";
        }

        try {
            rateService.update(rateId, form);
            redirectAttributes.addFlashAttribute("successMessage", "Designation rate updated successfully");
            return "redirect:/master/designation-rates";
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
            populateForm(model, form, rateId);
            return "master/designation-rates/form";
        }
    }

    @PostMapping("/{rateId}/delete")
    public String delete(
            @PathVariable Long rateId,
            @RequestParam(required = false) Long designationId,
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            RedirectAttributes redirectAttributes) {
        try {
            rateService.softDelete(rateId);
            redirectAttributes.addFlashAttribute("successMessage", "Designation rate deactivated successfully");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        redirectAttributes.addAttribute("designationId", designationId);
        redirectAttributes.addAttribute("includeInactive", includeInactive);
        redirectAttributes.addAttribute("page", page);
        redirectAttributes.addAttribute("size", size);
        return "redirect:/master/designation-rates";
    }

    @PostMapping("/{rateId}/restore")
    public String restore(
            @PathVariable Long rateId,
            @RequestParam(required = false) Long designationId,
            @RequestParam(defaultValue = "true") boolean includeInactive,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            RedirectAttributes redirectAttributes) {
        try {
            rateService.restore(rateId);
            redirectAttributes.addFlashAttribute("successMessage", "Designation rate restored successfully");
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        redirectAttributes.addAttribute("designationId", designationId);
        redirectAttributes.addAttribute("includeInactive", includeInactive);
        redirectAttributes.addAttribute("page", page);
        redirectAttributes.addAttribute("size", size);
        return "redirect:/master/designation-rates";
    }

    private void populateForm(Model model, ManpowerDesignationRateRequest form, Long rateId) {
        boolean isEdit = rateId != null;
        List<ManpowerDesignationMasterResponse> designations = getDesignations(false);
        ManpowerDesignationMasterResponse selectedDesignation = findDesignation(
                designations,
                form.getDesignationId());

        if (isEdit && selectedDesignation == null && form.getDesignationId() != null) {
            selectedDesignation = getDesignationIncludingInactive(form.getDesignationId());
            if (selectedDesignation != null) {
                List<ManpowerDesignationMasterResponse> formDesignations = new ArrayList<>(designations);
                formDesignations.add(selectedDesignation);
                formDesignations.sort(designationComparator());
                designations = List.copyOf(formDesignations);
            }
        }

        model.addAttribute("designationRateForm", form);
        model.addAttribute("rateId", rateId);
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("availableDesignations", designations);
        model.addAttribute("availableLevels", resolveFormLevels(selectedDesignation, form.getLevelCode(), isEdit));
    }

    private List<ManpowerDesignationMasterResponse> getDesignations(boolean includeInactive) {
        return designationService.getAll(includeInactive, Pageable.unpaged()).getContent().stream()
                .sorted(designationComparator())
                .toList();
    }

    private Comparator<ManpowerDesignationMasterResponse> designationComparator() {
        Comparator<String> textComparator = Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
        return Comparator.comparing(ManpowerDesignationMasterResponse::getDesignationName, textComparator)
                .thenComparing(ManpowerDesignationMasterResponse::getCategory, textComparator);
    }

    private ManpowerDesignationMasterResponse findDesignation(
            List<ManpowerDesignationMasterResponse> designations,
            Long designationId) {
        if (designationId == null) {
            return null;
        }
        return designations.stream()
                .filter(designation -> designationId.equals(designation.getDesignationId()))
                .findFirst()
                .orElse(null);
    }

    private ManpowerDesignationMasterResponse getDesignationIncludingInactive(Long designationId) {
        try {
            return designationService.getById(designationId, true);
        } catch (RuntimeException ex) {
            log.warn("Unable to resolve current designation for designationId={}", designationId, ex);
            return null;
        }
    }

    private List<ResourceLevelRefResponse> resolveFormLevels(
            ManpowerDesignationMasterResponse designation,
            String selectedLevelCode,
            boolean preserveSelectedLevel) {
        List<ResourceLevelRefResponse> levels = sortLevels(designation == null ? null : designation.getLevels());
        if (!preserveSelectedLevel || selectedLevelCode == null || selectedLevelCode.isBlank()
                || levels.stream().anyMatch(level -> selectedLevelCode.equalsIgnoreCase(level.getLevelCode()))) {
            return levels;
        }

        List<ResourceLevelRefResponse> formLevels = new ArrayList<>(levels);
        formLevels.add(ResourceLevelRefResponse.builder()
                .levelCode(selectedLevelCode.trim())
                .build());
        formLevels.sort(levelComparator());
        return List.copyOf(formLevels);
    }

    private List<ResourceLevelRefResponse> resolveMappedLevels(Long designationId) {
        if (designationId == null) {
            return List.of();
        }
        try {
            ManpowerDesignationMasterResponse designation = designationService.getById(designationId, false);
            if (designation.getLevels() == null || designation.getLevels().isEmpty()) {
                return List.of();
            }
            return sortLevels(designation.getLevels());
        } catch (RuntimeException ex) {
            log.warn("Unable to resolve mapped levels for designationId={}", designationId, ex);
            return List.of();
        }
    }

    private List<ResourceLevelRefResponse> sortLevels(Iterable<ResourceLevelRefResponse> levels) {
        if (levels == null) {
            return List.of();
        }
        List<ResourceLevelRefResponse> sortedLevels = new ArrayList<>();
        levels.forEach(level -> {
            if (level != null) {
                sortedLevels.add(level);
            }
        });
        sortedLevels.sort(levelComparator());
        return List.copyOf(sortedLevels);
    }

    private Comparator<ResourceLevelRefResponse> levelComparator() {
        Comparator<String> levelCodeComparator = Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER);
        return Comparator.comparing(ResourceLevelRefResponse::getLevelCode, levelCodeComparator);
    }
}
