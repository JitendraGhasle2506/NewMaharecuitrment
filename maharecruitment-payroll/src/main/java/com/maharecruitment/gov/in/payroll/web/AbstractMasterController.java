package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.core.Authentication;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.maharecruitment.gov.in.payroll.entity.PayrollBaseEntity;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;

/**
 * One list + form screen for a master table. A subclass only says which columns to show, which fields to
 * edit and how to copy them onto the entity, so every master gets the same behaviour: permission checks,
 * validation messages, activate/deactivate (nothing is physically deleted) and audit fields.
 */
public abstract class AbstractMasterController<E extends PayrollBaseEntity, ID> {

    private static final Logger log = LoggerFactory.getLogger(AbstractMasterController.class);

    protected final PayrollAccessService access;

    protected AbstractMasterController(PayrollAccessService access) {
        this.access = access;
    }

    protected abstract String basePath();

    protected abstract String title();

    protected abstract String subtitle();

    protected abstract String tab();

    protected abstract JpaRepository<E, ID> repository();

    protected abstract List<E> findAll();

    protected abstract List<String> columns();

    protected abstract List<String> cells(E entity);

    protected abstract List<MasterPage.Field> fields(E editing);

    protected abstract E newEntity();

    protected abstract String idText(E entity);

    protected abstract ID parseId(String raw);

    /** Copy request values onto the entity. Throw IllegalArgumentException with a plain message on bad input. */
    protected abstract void apply(E entity, Map<String, String> params);

    protected PayrollPermission viewPermission() {
        return PayrollPermission.MASTER_VIEW;
    }

    protected PayrollPermission managePermission() {
        return PayrollPermission.MASTER_MANAGE;
    }

    protected boolean canCreate() {
        return true;
    }

    protected boolean canToggle() {
        return true;
    }

    protected boolean isEditable(E entity) {
        return true;
    }

    /** Optional list filters (dropdowns above the table); the value field is filled in from the request. */
    protected List<MasterPage.Filter> filters() {
        return List.of();
    }

    /** Rows to list; {@code selected} maps filter name to chosen value (only filters that were chosen). */
    protected List<E> findAll(Map<String, String> selected) {
        return findAll();
    }

    protected String formHint() {
        return null;
    }

    protected String extraLinkLabel(E entity) {
        return null;
    }

    protected String extraLinkUrl(E entity) {
        return null;
    }

    @GetMapping
    public String page(@RequestParam(name = "edit", required = false) String edit,
            @RequestParam Map<String, String> allParams, Authentication authentication, Model model) {
        access.require(authentication, viewPermission());
        boolean canManage = access.has(authentication, managePermission());
        E editing = null;
        if (edit != null && !edit.isBlank() && canManage) {
            editing = repository().findById(parseId(edit)).orElse(null);
        }
        List<MasterPage.Row> rows = new ArrayList<>();
        Map<String, String> selected = new java.util.LinkedHashMap<>();
        List<MasterPage.Filter> shownFilters = new ArrayList<>();
        for (MasterPage.Filter f : filters()) {
            String v = allParams.get(f.name());
            v = v == null || v.isBlank() ? null : v.trim();
            if (v != null) {
                selected.put(f.name(), v);
            }
            shownFilters.add(new MasterPage.Filter(f.name(), f.label(), f.options(), v));
        }
        for (E entity : findAll(selected)) {
            rows.add(new MasterPage.Row(idText(entity), cells(entity), entity.isActive(), isEditable(entity),
                    extraLinkLabel(entity), extraLinkUrl(entity)));
        }
        model.addAttribute("page", new MasterPage(title(), subtitle(), basePath(), tab(), columns(), rows,
                fields(editing), editing == null ? null : idText(editing), canManage,
                canCreate() && canManage, canToggle(), formHint(), shownFilters));
        model.addAttribute("payrollTab", tab());
        return "payroll/master";
    }

    /**
     * Lets a screen create several records from one submit (for example one component for many employees).
     * Return one parameter map per record to create; the default is the single submitted map.
     */
    protected List<Map<String, String>> expand(Map<String, String> params, HttpServletRequest request) {
        return List.of(params);
    }

    /** Names a record in the "skipped" message of a multi-record save. */
    protected String describe(Map<String, String> params) {
        return params.toString();
    }

    private String saveBatch(List<Map<String, String>> batch, Authentication authentication,
            RedirectAttributes redirectAttributes, String back) {
        int saved = 0;
        List<String> skipped = new ArrayList<>();
        for (Map<String, String> item : batch) {
            try {
                E entity = newEntity();
                entity.setCreatedBy(authentication.getName());
                apply(entity, item);
                entity.setUpdatedBy(authentication.getName());
                repository().save(entity);
                saved++;
            } catch (IllegalArgumentException | IllegalStateException ex) {
                skipped.add(describe(item) + ": " + ex.getMessage());
            } catch (RuntimeException ex) {
                log.warn("Payroll master batch save failed on {}: {}", basePath(), ex.getMessage(), ex);
                skipped.add(describe(item) + ": could not be saved");
            }
        }
        if (saved > 0) {
            redirectAttributes.addFlashAttribute("successMessage", "Saved " + saved + " record(s)."
                    + (skipped.isEmpty() ? "" : " " + skipped.size() + " skipped, see below."));
        }
        if (!skipped.isEmpty()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Skipped: " + String.join(" | ", skipped));
        }
        return "redirect:" + (saved > 0 ? basePath() : back);
    }

    @PostMapping("/save")
    public String save(@RequestParam Map<String, String> params, Authentication authentication,
            RedirectAttributes redirectAttributes, HttpServletRequest request) {
        access.require(authentication, managePermission());
        String id = params.get("id");
        String back = basePath() + (id != null && !id.isBlank() ? "?edit=" + id : "");
        if ((id == null || id.isBlank()) && canCreate()) {
            try {
                List<Map<String, String>> batch = expand(params, request);
                if (batch.size() != 1) {
                    return saveBatch(batch, authentication, redirectAttributes, back);
                }
                params = batch.get(0);
            } catch (IllegalArgumentException ex) {
                redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
                return "redirect:" + back;
            }
        }
        try {
            E entity;
            if (id != null && !id.isBlank()) {
                entity = repository().findById(parseId(id))
                        .orElseThrow(() -> new IllegalArgumentException("Record not found"));
                if (!isEditable(entity)) {
                    throw new IllegalArgumentException("This record cannot be edited");
                }
            } else {
                if (!canCreate()) {
                    throw new IllegalArgumentException("New records cannot be added here");
                }
                entity = newEntity();
                entity.setCreatedBy(authentication.getName());
            }
            apply(entity, params);
            entity.setUpdatedBy(authentication.getName());
            repository().save(entity);
            redirectAttributes.addFlashAttribute("successMessage", "Saved.");
            return "redirect:" + basePath();
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
            return "redirect:" + back;
        } catch (RuntimeException ex) {
            log.warn("Payroll master save failed on {}: {}", basePath(), ex.getMessage(), ex);
            redirectAttributes.addFlashAttribute("errorMessage",
                    "Could not save. Check for a duplicate code or a missing value.");
            return "redirect:" + back;
        }
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable("id") String id, Authentication authentication,
            RedirectAttributes redirectAttributes) {
        access.require(authentication, managePermission());
        if (canToggle()) {
            repository().findById(parseId(id)).ifPresent(entity -> {
                entity.setActive(!entity.isActive());
                entity.setUpdatedBy(authentication.getName());
                repository().save(entity);
                redirectAttributes.addFlashAttribute("successMessage",
                        entity.isActive() ? "Activated." : "Deactivated.");
            });
        }
        return "redirect:" + basePath();
    }

    // ---------------------------------------------------------------- parsing helpers for subclasses

    protected static String required(Map<String, String> params, String name, String label) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value.trim();
    }

    protected static String optional(Map<String, String> params, String name) {
        String value = params.get(name);
        return value == null || value.isBlank() ? null : value.trim();
    }

    protected static BigDecimal decimal(Map<String, String> params, String name, String label, boolean required) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(label + " is required");
            }
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " must be a number");
        }
    }

    protected static int integer(Map<String, String> params, String name, String label, int defaultValue) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " must be a whole number");
        }
    }

    protected static LocalDate date(Map<String, String> params, String name, String label, boolean required) {
        String value = params.get(name);
        if (value == null || value.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(label + " is required");
            }
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " is not a valid date");
        }
    }

    protected static boolean checked(Map<String, String> params, String name) {
        String value = params.get(name);
        return value != null && ("true".equalsIgnoreCase(value) || "on".equalsIgnoreCase(value));
    }

    protected static String plain(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    protected static String dash(Object value) {
        return value == null || value.toString().isBlank() ? "-" : value.toString();
    }
}
