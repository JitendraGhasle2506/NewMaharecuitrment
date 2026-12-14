package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Context;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Result;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Selection;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * One screen to assign components to an employee: pick the employee, see every component with a checkbox, tick the
 * ones the employee gets and give each an amount.
 */
@Controller
@RequestMapping("/payroll/masters/employee-components/assign")
public class EmployeeComponentAssignController {

    public record EmployeeOption(Long id, String label) {
    }

    public record ComponentLine(Long componentId, String code, String name, String type, boolean inStructure,
            boolean assigned, String amount, boolean prorate, String period, boolean overridden, String percent,
            String bases) {

        public ComponentLine(Long componentId, String code, String name, String type, boolean inStructure,
                boolean assigned, String amount, boolean prorate, String period, boolean overridden) {
            this(componentId, code, name, type, inStructure, assigned, amount, prorate, period, overridden, "", "");
        }
    }

    private final PayrollAccessService access;
    private final EmployeeComponentService service;
    private final PayComponentRepository componentRepository;
    private final PayrollRunService runService;

    public EmployeeComponentAssignController(PayrollAccessService access, EmployeeComponentService service,
            PayComponentRepository componentRepository, PayrollRunService runService) {
        this.access = access;
        this.service = service;
        this.componentRepository = componentRepository;
        this.runService = runService;
    }

    @GetMapping
    public String view(@RequestParam(name = "employeeId", required = false) Long employeeId,
            @RequestParam(name = "effectiveFrom", required = false) String effectiveFrom,
            @RequestParam(name = "effectiveTo", required = false) String effectiveTo,
            Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.SALARY_ASSIGN);
        Context context = service.load();
        List<EmployeeOption> employees = new ArrayList<>();
        for (EmployeeEntity employee : context.employees().values()) {
            employees.add(new EmployeeOption(employee.getEmployeeId(), service.label(context, employee.getEmployeeId())));
        }
        model.addAttribute("employees", employees);
        model.addAttribute("employeeId", employeeId);
        String fromText = effectiveFrom == null || effectiveFrom.isBlank()
                ? LocalDate.now().withDayOfMonth(1).toString() : effectiveFrom;
        model.addAttribute("effectiveFrom", fromText);
        model.addAttribute("effectiveTo", effectiveTo == null ? "" : effectiveTo);
        model.addAttribute("payrollTab", "employee-components-assign");
        model.addAttribute("lines", List.of());

        if (employeeId == null) {
            return "payroll/employee-components-assign";
        }
        if (!context.employees().containsKey(employeeId)) {
            model.addAttribute("errorMessage", "Payroll is only for MAHAIT employees");
            return "payroll/employee-components-assign";
        }
        LocalDate from;
        try {
            from = LocalDate.parse(fromText);
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", "Enter a valid Effective from date");
            return "payroll/employee-components-assign";
        }

        Map<Long, EmployeeComponent> current = new java.util.HashMap<>();
        for (EmployeeComponent row : service.coveringRows(context, employeeId, from)) {
            current.putIfAbsent(row.getComponent().getId(), row);
        }
        // a component not in force on the chosen date but given in an earlier period: its last amount is shown as the
        // starting point (not ticked), so only what changes needs typing
        Map<Long, EmployeeComponent> previous = new java.util.HashMap<>();
        for (EmployeeComponent row : context.existingFor(employeeId)) { // newest start date first
            if (row.getEffectiveFrom().isBefore(from) && !current.containsKey(row.getComponent().getId())) {
                previous.putIfAbsent(row.getComponent().getId(), row);
            }
        }
        // amounts of the components that come from the salary structure (with the employee's overrides applied)
        var salary = service.currentSalary(employeeId, from);
        Map<String, BigDecimal> structureAmounts = new java.util.HashMap<>();
        Map<String, Boolean> effectiveProrate = new java.util.HashMap<>();
        Map<String, com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule> structureRules = new java.util.HashMap<>();
        if (salary.isPresent()) {
            structureRules.putAll(runService.ruleMap(salary.get().getStructure().getId()));
            effectiveProrate.putAll(runService.ruleProrate(salary.get().getStructure().getId()));
            effectiveProrate.putAll(salary.get().prorateOverrideMap());
            try {
                runService.preview(salary.get()).lines().forEach(l -> structureAmounts.put(l.code(), l.amount()));
            } catch (RuntimeException ex) {
                model.addAttribute("errorMessage", "Structure amounts could not be calculated: " + ex.getMessage());
            }
        } else {
            model.addAttribute("infoMessage", "This employee has no salary structure for " + from
                    + ", so pay comes only from the components ticked below. Tick a component, enter its amount and save; untick to unmap it.");
        }
        // an employee with no salary structure still gets DA, HRA and the like worked out from Basic, using the
        // percentages of the standard (first) structure; they stay editable
        Map<String, com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule> suggestedRules =
                salary.isPresent() ? Map.of() : runService.defaultRuleMap();
        List<ComponentLine> lines = new ArrayList<>();
        for (PayComponent component : componentRepository.findAllByOrderByDisplayOrderAscIdAsc()) {
            if (!component.isActive()) {
                continue;
            }
            EmployeeComponent row = current.get(component.getId());
            boolean inStructure = context.inStructure(employeeId, component.getId());
            if (inStructure) {
                String code = component.getCode().toUpperCase(java.util.Locale.ROOT);
                BigDecimal amount = structureAmounts.get(code);
                boolean overridden = salary.isPresent() && salary.get().getOverrides().containsKey(code);
                lines.add(new ComponentLine(component.getId(), component.getCode(), component.getName(),
                        component.getType().name(), true, false, amount == null ? "" : amount.stripTrailingZeros().toPlainString(),
                        effectiveProrate.getOrDefault(code, true), "Salary structure", overridden,
                        percentOf(structureRules.get(code)), basesOf(structureRules.get(code))));
            } else {
                EmployeeComponent shown = row != null ? row : previous.get(component.getId());
                lines.add(new ComponentLine(component.getId(), component.getCode(), component.getName(),
                        component.getType().name(), false, row != null,
                        shown == null ? "" : shown.getAmount().stripTrailingZeros().toPlainString(),
                        shown == null || shown.isProrate(),
                        shown == null ? "" : (row == null ? "Earlier: " : "") + shown.getEffectiveFrom() + " to "
                                + (shown.getEffectiveTo() == null ? "open" : shown.getEffectiveTo()),
                        false, percentOf(suggestedRules.get(component.getCode().toUpperCase(java.util.Locale.ROOT))),
                        basesOf(suggestedRules.get(component.getCode().toUpperCase(java.util.Locale.ROOT)))));
            }
        }
        model.addAttribute("lines", lines);
        model.addAttribute("employeeLabel", service.label(context, employeeId));
        return "payroll/employee-components-assign";
    }

    /** Live figures for the screen: what every structure rule gives for the amounts typed so far. Nothing is saved. */
    @PostMapping("/preview")
    @org.springframework.web.bind.annotation.ResponseBody
    public Map<String, String> preview(@RequestParam("employeeId") Long employeeId,
            @RequestParam(name = "effectiveFrom", required = false) String effectiveFrom,
            @RequestParam Map<String, String> params, Authentication authentication) {
        access.require(authentication, PayrollPermission.SALARY_ASSIGN);
        LocalDate date;
        try {
            date = effectiveFrom == null || effectiveFrom.isBlank() ? LocalDate.now() : LocalDate.parse(effectiveFrom);
        } catch (RuntimeException ex) {
            date = LocalDate.now();
        }
        var salary = service.currentSalary(employeeId, date);
        Long structureId = salary.isPresent() ? salary.get().getStructure().getId() : runService.defaultStructureId();
        BigDecimal input = salary.isPresent() && salary.get().getInputAmount() != null ? salary.get().getInputAmount() : BigDecimal.ZERO;
        BigDecimal ctc = salary.isPresent() && salary.get().getCtcAmount() != null ? salary.get().getCtcAmount() : BigDecimal.ZERO;
        Map<String, BigDecimal> overrides = new java.util.HashMap<>();
        if (salary.isPresent()) {
            overrides.putAll(salary.get().getOverrides());
        }
        params.forEach((key, value) -> {
            if (key.startsWith("ov_") && value != null && !value.isBlank()) {
                try {
                    overrides.put(key.substring(3).toUpperCase(java.util.Locale.ROOT), new BigDecimal(value.trim()));
                } catch (NumberFormatException ignored) {
                    // a half typed number is ignored until it is complete
                }
            }
        });
        Map<String, String> result = new java.util.LinkedHashMap<>();
        var amounts = runService.liveAmounts(structureId, input, ctc, overrides);
        amounts.forEach((code, amount) -> result.put(code, amount.stripTrailingZeros().toPlainString()));

        BigDecimal rulePf = amounts.get("PF_ER");
        if (overrides.containsKey("PF_ER")) {
            Map<String, BigDecimal> withoutPf = new java.util.HashMap<>(overrides);
            withoutPf.remove("PF_ER");
            rulePf = runService.liveAmounts(structureId, input, ctc, withoutPf).get("PF_ER");
        }
        if (rulePf != null) {
            result.put("PF_ER_RULE", rulePf.stripTrailingZeros().toPlainString());
        }
        return result;
    }

    @PostMapping("/save")
    public String save(@RequestParam Map<String, String> params,
            @RequestParam(name = "componentIds", required = false) List<Long> componentIds,
            Authentication authentication, RedirectAttributes redirectAttributes) {
        access.require(authentication, PayrollPermission.SALARY_ASSIGN);
        String effectiveFrom = params.get("effectiveFrom");
        String effectiveTo = params.get("effectiveTo");
        String employeeParam = params.get("employeeId");
        String back = UriComponentsBuilder.fromPath("/payroll/masters/employee-components/assign")
                .queryParam("employeeId", employeeParam)
                .queryParam("effectiveFrom", effectiveFrom)
                .queryParam("effectiveTo", effectiveTo == null ? "" : effectiveTo).build().toUriString();
        try {
            if (employeeParam == null || employeeParam.isBlank()) {
                throw new IllegalArgumentException("Choose an employee");
            }
            Long employeeId = Long.valueOf(employeeParam);
            LocalDate from = parseDate(effectiveFrom, "Effective from", true);
            LocalDate to = parseDate(effectiveTo, "Effective to", false);
            String remarks = params.get("remarks") == null || params.get("remarks").isBlank() ? null : params.get("remarks").trim();

            List<Selection> selections = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            for (Long componentId : componentIds == null ? List.<Long>of() : componentIds) {
                if (!params.containsKey("assign_" + componentId) && !params.containsKey("seen_" + componentId)) {
                    continue; // disabled on the form (already in the structure): leave it alone
                }
                boolean assigned = params.containsKey("assign_" + componentId);
                BigDecimal amount = null;
                String raw = params.get("amt_" + componentId);
                if (assigned) {
                    if (raw == null || raw.isBlank()) {
                        problems.add("component " + componentId + ": enter an amount for every ticked component");
                        continue;
                    }
                    try {
                        amount = new BigDecimal(raw.trim());
                    } catch (NumberFormatException ex) {
                        problems.add("component " + componentId + ": '" + raw + "' is not a number");
                        continue;
                    }
                }
                selections.add(new Selection(componentId, assigned, amount, params.containsKey("prorate_" + componentId)));
            }
            Result result = service.saveForEmployee(employeeId, selections, from, to, remarks, authentication.getName());
            problems.addAll(result.skipped());

            // amounts typed over structure components become overrides on the employee's salary
            List<EmployeeComponentService.OverrideChange> overrides = new ArrayList<>();
            for (Long componentId : componentIds == null ? List.<Long>of() : componentIds) {
                String original = params.get("sorig_" + componentId);
                if (original == null) {
                    continue;
                }
                String typed = params.get("samt_" + componentId);
                boolean wasOverridden = "1".equals(params.get("sover_" + componentId));
                // a structure component is "removed" for the employee when its override is 0
                boolean wasRemoved = wasOverridden && (original.isBlank() || new BigDecimal(original).signum() == 0);
                boolean hasCheckbox = params.containsKey("sseen_" + componentId);
                boolean ticked = !hasCheckbox || params.containsKey("sassign_" + componentId);
                if (!ticked) {
                    if (!wasRemoved) {
                        overrides.add(new EmployeeComponentService.OverrideChange(componentId, BigDecimal.ZERO));
                    }
                    continue;
                }
                boolean blank = typed == null || typed.isBlank();
                BigDecimal newAmount = null;
                if (!blank) {
                    try {
                        newAmount = new BigDecimal(typed.trim());
                    } catch (NumberFormatException ex) {
                        problems.add("component " + componentId + ": '" + typed + "' is not a number");
                        continue;
                    }
                }
                if (wasRemoved) {
                    // ticked again: back to the structure amount, unless a different amount was typed
                    boolean typedAmount = newAmount != null && newAmount.signum() != 0;
                    overrides.add(new EmployeeComponentService.OverrideChange(componentId, typedAmount ? newAmount : null));
                } else if (blank) {
                    if (wasOverridden) {
                        overrides.add(new EmployeeComponentService.OverrideChange(componentId, null)); // back to the structure amount
                    }
                } else if (original.isBlank() || newAmount.compareTo(new BigDecimal(original)) != 0) {
                    overrides.add(new EmployeeComponentService.OverrideChange(componentId, newAmount));
                }
            }
            // loss-of-pay proration of structure components: only the ones whose tick changed are sent
            List<EmployeeComponentService.ProrateChange> prorateChanges = new ArrayList<>();
            for (Long componentId : componentIds == null ? List.<Long>of() : componentIds) {
                String was = params.get("sporig_" + componentId);
                if (was == null) {
                    continue;
                }
                boolean now = params.containsKey("sprorate_" + componentId);
                if (now != "1".equals(was)) {
                    prorateChanges.add(new EmployeeComponentService.ProrateChange(componentId, now));
                }
            }
            int overridden = 0;
            try {
                overridden = service.saveOverrides(employeeId, from, overrides, prorateChanges, authentication.getName(), problems);
            } catch (IllegalArgumentException ex) {
                problems.add(ex.getMessage());
            }

            redirectAttributes.addFlashAttribute("successMessage", "Saved: " + result.created() + " assigned, "
                    + result.updated() + " amount(s) changed, " + result.removed() + " removed, "
                    + overridden + " structure amount(s) overridden."
                    + (problems.isEmpty() ? "" : " " + problems.size() + " not saved, see below."));
            if (!problems.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "Not saved: " + String.join(" | ", problems));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:" + back;
    }

    /** The percent of a "percent of components" rule (DA, HRA) so the screen can recalculate it live, else blank. */
    private static String percentOf(com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule rule) {
        return rule != null && rule.method() == com.maharecruitment.gov.in.payroll.entity.CalcMethod.PERCENT_OF_COMPONENTS
                && rule.value() != null ? rule.value().stripTrailingZeros().toPlainString() : "";
    }

    private static String basesOf(com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule rule) {
        return rule != null && rule.method() == com.maharecruitment.gov.in.payroll.entity.CalcMethod.PERCENT_OF_COMPONENTS
                ? String.join(",", rule.baseCodes()) : "";
    }

    private static LocalDate parseDate(String value, String label, boolean required) {
        if (value == null || value.isBlank()) {
            if (required) {
                throw new IllegalArgumentException(label + " is required");
            }
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(label + " is not a valid date");
        }
    }
}
