package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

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
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Cell;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Context;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService.Result;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Component grid: choose components and a period once, then type an amount per employee and component and save
 * them all together. A blank cell means "no such component for this employee".
 */
@Controller
@RequestMapping("/payroll/masters/employee-components/grid")
public class EmployeeComponentGridController {

    public record GridCell(Long componentId, String value, boolean blocked, String code) {
        public GridCell(Long componentId, String value, boolean blocked) {
            this(componentId, value, blocked, "");
        }
    }

    public record GridRow(Long employeeId, String label, String designation, String status, List<GridCell> cells) {
    }

    private final PayrollAccessService access;
    private final EmployeeComponentService service;
    private final PayComponentRepository componentRepository;

    private final com.maharecruitment.gov.in.payroll.service.PayrollRunService runService;

    public EmployeeComponentGridController(PayrollAccessService access, EmployeeComponentService service,
            PayComponentRepository componentRepository,
            com.maharecruitment.gov.in.payroll.service.PayrollRunService runService) {
        this.runService = runService;
        this.access = access;
        this.service = service;
        this.componentRepository = componentRepository;
    }

    @GetMapping
    public String grid(@RequestParam(name = "componentIds", required = false) List<Long> componentIds,
            @RequestParam(name = "effectiveFrom", required = false) String effectiveFrom,
            @RequestParam(name = "effectiveTo", required = false) String effectiveTo,
            Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.SALARY_ASSIGN);
        List<PayComponent> allComponents = componentRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(PayComponent::isActive).toList();
        model.addAttribute("allComponents", allComponents);
        model.addAttribute("effectiveFrom", effectiveFrom == null ? LocalDate.now().withDayOfMonth(1).toString() : effectiveFrom);
        model.addAttribute("effectiveTo", effectiveTo == null ? "" : effectiveTo);
        model.addAttribute("payrollTab", "employee-components-grid");
        model.addAttribute("selectedIds", componentIds == null ? List.of() : componentIds);

        if (componentIds == null || componentIds.isEmpty()) {
            model.addAttribute("selected", List.of());
            return "payroll/employee-components-grid";
        }
        LocalDate from;
        try {
            from = LocalDate.parse(effectiveFrom);
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", "Enter a valid Effective from date");
            model.addAttribute("selected", List.of());
            return "payroll/employee-components-grid";
        }

        Map<Long, PayComponent> byId = allComponents.stream().collect(Collectors.toMap(PayComponent::getId, c -> c));
        List<PayComponent> selected = componentIds.stream().distinct().map(byId::get)
                .filter(java.util.Objects::nonNull).toList();
        Context context = service.load();
        Map<Long, Boolean> prorate = new HashMap<>();
        List<GridRow> rows = new ArrayList<>();
        for (EmployeeEntity employee : context.employees().values()) {
            List<GridCell> cells = new ArrayList<>();
            for (PayComponent component : selected) {
                String value = "";
                boolean blocked = context.inStructure(employee.getEmployeeId(), component.getId());
                // the amount already in force on the chosen date (or the latest earlier one), so the grid starts from
                // the previous figures and only the changes need typing
                for (EmployeeComponent existing : service.coveringRows(context, employee.getEmployeeId(), from)) {
                    if (existing.getComponent().getId().equals(component.getId())) {
                        value = existing.getAmount().stripTrailingZeros().toPlainString();
                        prorate.putIfAbsent(component.getId(), existing.isProrate());
                        break;
                    }
                }
                cells.add(new GridCell(component.getId(), value, blocked, component.getCode()));
            }
            rows.add(new GridRow(employee.getEmployeeId(),
                    (employee.getEmployeeCode() == null ? "-" : employee.getEmployeeCode()) + " - " + employee.getFullName(),
                    employee.getDesignation() == null ? "" : employee.getDesignation().getDesignationName(),
                    employee.getStatus(), cells));
        }
        model.addAttribute("selected", selected);
        model.addAttribute("rows", rows);
        model.addAttribute("prorate", prorate);
        return "payroll/employee-components-grid";
    }

    /** Live figures for one employee row of the grid: what every structure rule gives for the amounts typed so far. */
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
        Map<String, BigDecimal> typed = new HashMap<>();
        params.forEach((key, value) -> {
            if (key.startsWith("ov_") && value != null && !value.isBlank()) {
                try {
                    typed.put(key.substring(3).toUpperCase(java.util.Locale.ROOT), new BigDecimal(value.trim()));
                } catch (NumberFormatException ignored) {
                    // a half typed number is ignored until it is complete
                }
            }
        });
        Map<String, String> result = new java.util.LinkedHashMap<>();
        runService.liveForEmployee(employeeId, date, typed)
                .forEach((code, amount) -> result.put(code, amount.stripTrailingZeros().toPlainString()));
        // PF by the salary rules alone (ignoring a PF typed or ticked on the grid): the grid shows the
        // "PF min 3000" tick only for employees whose rule PF reaches 3000
        Map<String, BigDecimal> withoutPf = new HashMap<>(typed);
        withoutPf.remove("PF_ER");
        BigDecimal rulePf = runService.liveForEmployee(employeeId, date, withoutPf).get("PF_ER");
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
        String back = UriComponentsBuilder.fromPath("/payroll/masters/employee-components/grid")
                .queryParam("componentIds", componentIds == null ? List.of() : componentIds)
                .queryParam("effectiveFrom", effectiveFrom)
                .queryParam("effectiveTo", effectiveTo == null ? "" : effectiveTo).build().toUriString();
        try {
            if (componentIds == null || componentIds.isEmpty()) {
                throw new IllegalArgumentException("Choose at least one component");
            }
            LocalDate from = parseDate(effectiveFrom, "Effective from", true);
            LocalDate to = parseDate(effectiveTo, "Effective to", false);
            String remarks = params.get("remarks") == null || params.get("remarks").isBlank() ? null : params.get("remarks").trim();

            Context context = service.load();
            List<Cell> cells = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            for (Long employeeId : context.employees().keySet()) {
                for (Long componentId : componentIds) {
                    String key = "amt_" + employeeId + "_" + componentId;
                    if (!params.containsKey(key)) {
                        continue; // not on the form (blocked cell): leave it alone
                    }
                    String raw = params.get(key);
                    BigDecimal amount = null;
                    if (raw != null && !raw.isBlank()) {
                        try {
                            amount = new BigDecimal(raw.trim());
                        } catch (NumberFormatException ex) {
                            problems.add(service.label(context, employeeId) + ": '" + raw + "' is not a number");
                            continue;
                        }
                    }
                    cells.add(new Cell(employeeId, componentId, amount, params.containsKey("prorate_" + componentId)));
                }
            }
            Result result = service.saveGrid(cells, from, to, remarks, authentication.getName());
            problems.addAll(result.skipped());

            redirectAttributes.addFlashAttribute("successMessage", "Saved: " + result.created() + " added, "
                    + result.updated() + " updated, " + result.removed() + " removed."
                    + (problems.isEmpty() ? "" : " " + problems.size() + " skipped, see below."));
            if (!problems.isEmpty()) {
                redirectAttributes.addFlashAttribute("errorMessage", "Skipped: " + String.join(" | ", problems));
            }
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:" + back;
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
