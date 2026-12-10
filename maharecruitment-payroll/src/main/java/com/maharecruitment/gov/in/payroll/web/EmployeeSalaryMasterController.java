package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.SalaryStructure;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.entity.BillGroup;
import com.maharecruitment.gov.in.payroll.service.BillGroupService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.payroll.service.PayrollRunService;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/** Which salary structure and amounts each MAHAIT employee has, with revision history by effective date. */
@Controller
@RequestMapping("/payroll/masters/salaries")
public class EmployeeSalaryMasterController extends AbstractMasterController<EmployeeSalary, Long> {

    private final EmployeeSalaryRepository repository;
    private final SalaryStructureRepository structureRepository;
    private final PayrollEmployeeRepository employeeRepository;
    private final PayComponentRepository componentRepository;
    private final PayrollRunService runService;
    private final BillGroupService billGroupService;

    public EmployeeSalaryMasterController(PayrollAccessService access, EmployeeSalaryRepository repository,
            SalaryStructureRepository structureRepository, PayrollEmployeeRepository employeeRepository,
            PayComponentRepository componentRepository, PayrollRunService runService,
            BillGroupService billGroupService) {
        super(access);
        this.repository = repository;
        this.structureRepository = structureRepository;
        this.employeeRepository = employeeRepository;
        this.componentRepository = componentRepository;
        this.runService = runService;
        this.billGroupService = billGroupService;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/salaries";
    }

    @Override
    protected String title() {
        return "Employee Salary";
    }

    @Override
    protected String subtitle() {
        return "MAHAIT employees only. To revise a salary, add a new row with a later effective-from date "
                + "and set the end date of the old one.";
    }

    @Override
    protected String tab() {
        return "salaries";
    }

    @Override
    protected String formHint() {
        return "Only the employee is required. To pay an employee only from components, leave the structure, INPUT, CTC and "
                + "dates empty and give the components on Payroll > Assign components. If you do choose a structure: INPUT is the "
                + "figure rules call INPUT (for example the Basic scale); CTC is the Total used by balancing rules. Overrides: one "
                + "per line as CODE=amount, for example HI=424.";
    }

    @Override
    protected PayrollPermission managePermission() {
        return PayrollPermission.SALARY_ASSIGN;
    }

    @Override
    protected JpaRepository<EmployeeSalary, Long> repository() {
        return repository;
    }

    private Map<Long, EmployeeEntity> mahaitEmployees() {
        return employeeRepository.findAllMahait().stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, e -> e, (a, b) -> a, LinkedHashMap::new));
    }

    @Override
    protected List<EmployeeSalary> findAll() {
        Map<Long, EmployeeEntity> employees = mahaitEmployees();
        return repository.findAllByOrderByEmployeeIdAscEffectiveFromDesc().stream()
                .filter(s -> employees.containsKey(s.getEmployeeId())).toList();
    }

    @Override
    protected List<String> columns() {
        return List.of("Employee", "Structure", "INPUT", "CTC", "Pay bill month", "Pay bill year", "Bill group", "Overrides");
    }

    @Override
    protected List<String> cells(EmployeeSalary salary) {
        EmployeeEntity employee = mahaitEmployees().get(salary.getEmployeeId());
        String name = employee == null ? String.valueOf(salary.getEmployeeId())
                : dash(employee.getEmployeeCode()) + " - " + employee.getFullName();
        String overrides = salary.getOverrides().entrySet().stream()
                .map(e -> e.getKey() + "=" + plain(e.getValue())).collect(Collectors.joining(", "));
        return List.of(name, salary.getStructure().getName(), dash(plain(salary.getInputAmount())),
                dash(plain(salary.getCtcAmount())),
                java.time.Month.of(salary.getEffectiveFrom().getMonthValue()).getDisplayName(
                        java.time.format.TextStyle.FULL, Locale.ENGLISH),
                String.valueOf(salary.getEffectiveFrom().getYear()), groupName(salary.getBillGroupId()), dash(overrides));
    }

    private static List<MasterPage.Option> yearOptions(Integer keep) {
        int now = LocalDate.now().getYear();
        int from = Math.min(now - 5, keep == null ? now : keep);
        int to = Math.max(now + 1, keep == null ? now : keep);
        List<MasterPage.Option> years = new java.util.ArrayList<>();
        for (int y = to; y >= from; y--) {
            years.add(new MasterPage.Option(String.valueOf(y), String.valueOf(y)));
        }
        return years;
    }

    private String groupName(Long id) {
        if (id == null) {
            return "-";
        }
        return billGroupService.groups().stream().filter(g -> g.getId().equals(id)).map(BillGroup::getName).findFirst()
                .orElse("-");
    }

    @Override
    protected String extraLinkLabel(EmployeeSalary salary) {
        return "Preview";
    }

    @Override
    protected String extraLinkUrl(EmployeeSalary salary) {
        return basePath() + "/" + salary.getId() + "/preview";
    }

    @Override
    protected List<MasterPage.Field> fields(EmployeeSalary editing) {
        boolean edit = editing != null;
        List<MasterPage.Option> employees = mahaitEmployees().values().stream()
                .map(e -> new MasterPage.Option(String.valueOf(e.getEmployeeId()),
                        dash(e.getEmployeeCode()) + " - " + e.getFullName()))
                .toList();
        List<MasterPage.Option> structures = structureRepository.findAllByOrderByNameAsc().stream()
                .filter(SalaryStructure::isActive)
                .map(s -> new MasterPage.Option(String.valueOf(s.getId()), s.getName())).toList();
        String overrides = edit ? editing.getOverrides().entrySet().stream()
                .map(e -> e.getKey() + "=" + plain(e.getValue())).collect(Collectors.joining("\n")) : "";
        return List.of(
                MasterPage.Field.select("employeeId", "MAHAIT employee", edit ? String.valueOf(editing.getEmployeeId()) : "",
                        true, "Only employees of type MAHAIT are listed.", employees),
                MasterPage.Field.select("structureId", "Salary structure (optional)", edit ? String.valueOf(editing.getStructure().getId()) : "",
                        false, "Leave empty to pay only from the components assigned on Assign components.", structures),
                MasterPage.Field.number("inputAmount", "INPUT amount", edit ? plain(editing.getInputAmount()) : "", false,
                        "For example the Basic scale."),
                MasterPage.Field.number("ctcAmount", "CTC (Total)", edit ? plain(editing.getCtcAmount()) : "", false,
                        "Needed when the structure has a balancing component."),
                MasterPage.Field.select("billMonth", "Pay bill month", edit ? String.valueOf(editing.getEffectiveFrom().getMonthValue()) : "",
                        false, "The salary applies from this month and carries forward until it is changed. Leave empty to start from the joining date.",
                        java.util.stream.IntStream.rangeClosed(1, 12).mapToObj(m -> new MasterPage.Option(String.valueOf(m),
                                java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH))).toList()),
                MasterPage.Field.select("billYear", "Pay bill year", edit ? String.valueOf(editing.getEffectiveFrom().getYear()) : "",
                        false, "Used with the month; defaults to this year.", yearOptions(edit ? editing.getEffectiveFrom().getYear() : null)),
                MasterPage.Field.select("billGroupId", "Bill group (optional)", edit && editing.getBillGroupId() != null
                        ? String.valueOf(editing.getBillGroupId()) : "", false,
                        "The employee is attached to this group from the pay bill month. Manage groups on Payroll > Bill groups.",
                        billGroupService.activeGroups().stream().map(g -> new MasterPage.Option(String.valueOf(g.getId()),
                                g.getName() + " (" + g.getBillType().label() + ")")).toList()),
                MasterPage.Field.textarea("overrides", "Overrides (CODE=amount per line)", overrides, null));
    }

    @Override
    protected EmployeeSalary newEntity() {
        return new EmployeeSalary();
    }

    @Override
    protected String idText(EmployeeSalary entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    /** The rule-less structure used when an employee is paid only from assigned components; created on first use. */
    private SalaryStructure componentsOnlyStructure() {
        return structureRepository.findByNameIgnoreCase(PayrollRunService.COMPONENTS_ONLY).orElseGet(() -> {
            SalaryStructure created = new SalaryStructure();
            created.setName(PayrollRunService.COMPONENTS_ONLY);
            created.setDescription("No rules: the employee is paid only from the components assigned on Assign components.");
            created.setCreatedBy("SYSTEM");
            return structureRepository.save(created);
        });
    }

    @Override
    protected void apply(EmployeeSalary salary, Map<String, String> params) {
        Long employeeId = Long.valueOf(required(params, "employeeId", "Employee"));
        if (!mahaitEmployees().containsKey(employeeId)) {
            throw new IllegalArgumentException("Payroll is only for MAHAIT employees");
        }
        String structureParam = optional(params, "structureId");
        SalaryStructure structure = structureParam == null ? componentsOnlyStructure()
                : structureRepository.findById(Long.valueOf(structureParam))
                        .orElseThrow(() -> new IllegalArgumentException("Structure not found"));
        String monthParam = optional(params, "billMonth");
        String yearParam = optional(params, "billYear");
        LocalDate from = null;
        if (monthParam != null || yearParam != null) {
            try {
                int month = monthParam == null ? LocalDate.now().getMonthValue() : Integer.parseInt(monthParam);
                int year = yearParam == null ? LocalDate.now().getYear() : Integer.parseInt(yearParam);
                from = LocalDate.of(year, month, 1);
            } catch (NumberFormatException | java.time.DateTimeException ex) {
                throw new IllegalArgumentException("Pay bill month or year is not valid");
            }
        }
        if (from == null) {
            LocalDate joined = mahaitEmployees().get(employeeId).getJoiningDate();
            from = joined != null ? joined : LocalDate.now().withDayOfMonth(1);
        }
        LocalDate to = salary.getId() == null ? null : salary.getEffectiveTo(); // an end date is set by the next revision
        if (to != null && to.isBefore(from)) {
            throw new IllegalArgumentException("Effective to is before effective from");
        }
        for (EmployeeSalary other : repository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()) {
            if (!other.getEmployeeId().equals(employeeId) || !other.isActive()
                    || (salary.getId() != null && salary.getId().equals(other.getId()))) {
                continue;
            }
            LocalDate otherEnd = other.getEffectiveTo() == null ? LocalDate.MAX : other.getEffectiveTo();
            LocalDate thisEnd = to == null ? LocalDate.MAX : to;
            if (!from.isAfter(otherEnd) && !other.getEffectiveFrom().isAfter(thisEnd)) {
                throw new IllegalArgumentException("Dates overlap another salary of this employee ("
                        + other.getEffectiveFrom() + " to " + (other.getEffectiveTo() == null ? "open" : other.getEffectiveTo())
                        + "). End that one first.");
            }
        }

        Map<String, BigDecimal> overrides = new LinkedHashMap<>();
        String text = params.get("overrides");
        if (text != null && !text.isBlank()) {
            for (String line : text.split("\\r?\\n")) {
                if (line.isBlank()) {
                    continue;
                }
                String[] parts = line.split("=", 2);
                if (parts.length != 2) {
                    throw new IllegalArgumentException("Override '" + line.trim() + "' must look like CODE=amount");
                }
                String code = parts[0].trim().toUpperCase(Locale.ROOT);
                if (componentRepository.findByCodeIgnoreCase(code).isEmpty()) {
                    throw new IllegalArgumentException("Override " + code + " is not a pay component");
                }
                try {
                    overrides.put(code, new BigDecimal(parts[1].trim()));
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("Override " + code + " amount is not a number");
                }
            }
        }

        BigDecimal inputAmount = decimal(params, "inputAmount", "INPUT amount", false);
        BigDecimal ctcAmount = decimal(params, "ctcAmount", "CTC", false);
        // without these the structure would calculate to 0 (for example Basic = INPUT) and the payslip would be empty
        String missing = runService.missingInputs(structure.getId(), inputAmount, ctcAmount, overrides);
        if (missing != null) {
            throw new IllegalArgumentException(missing);
        }

        salary.setEmployeeId(employeeId);
        salary.setStructure(structure);
        salary.setInputAmount(inputAmount);
        salary.setCtcAmount(ctcAmount);
        salary.setEffectiveFrom(from);
        salary.setEffectiveTo(to);
        String groupParam = optional(params, "billGroupId");
        if (groupParam == null) {
            salary.setBillGroupId(null);
        } else {
            BillGroup group = billGroupService.require(Long.valueOf(groupParam));
            salary.setBillGroupId(group.getId());
            // billed in this group from the pay bill month; already a member for those dates is fine
            billGroupService.addMembers(group.getId(), List.of(employeeId), from, null, "Set on employee salary", "SYSTEM");
        }
        salary.getOverrides().clear();
        salary.getOverrides().putAll(overrides);
    }

    @GetMapping("/{id}/preview")
    public String preview(@PathVariable("id") Long id, Authentication authentication, Model model) {
        access.require(authentication, PayrollPermission.MASTER_VIEW);
        EmployeeSalary salary = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("Salary not found"));
        EmployeeEntity employee = mahaitEmployees().get(salary.getEmployeeId());
        model.addAttribute("salary", salary);
        model.addAttribute("employeeLabel", employee == null ? String.valueOf(salary.getEmployeeId())
                : dash(employee.getEmployeeCode()) + " - " + employee.getFullName());
        try {
            model.addAttribute("preview", runService.preview(salary));
        } catch (RuntimeException ex) {
            model.addAttribute("errorMessage", ex.getMessage());
        }
        model.addAttribute("payrollTab", "salaries");
        return "payroll/salary-preview";
    }
}
