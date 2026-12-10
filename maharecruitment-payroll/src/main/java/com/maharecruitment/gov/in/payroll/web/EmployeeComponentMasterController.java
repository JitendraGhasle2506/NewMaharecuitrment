package com.maharecruitment.gov.in.payroll.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.service.EmployeeComponentService;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;
import com.maharecruitment.gov.in.payroll.service.PayrollPermission;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Extra components for one employee. They are added on top of the structure for the months they are effective and
 * show only on that employee's run and payslip. The component itself (name, type, payslip visibility) comes from
 * the Components master, so a new kind of allowance or recovery is created there first.
 */
@Controller
@RequestMapping("/payroll/masters/employee-components")
public class EmployeeComponentMasterController extends AbstractMasterController<EmployeeComponent, Long> {

    private final EmployeeComponentRepository repository;
    private final PayrollEmployeeRepository employeeRepository;
    private final PayComponentRepository componentRepository;
    private final EmployeeComponentService service;

    public EmployeeComponentMasterController(PayrollAccessService access, EmployeeComponentRepository repository,
            PayrollEmployeeRepository employeeRepository, PayComponentRepository componentRepository,
            EmployeeComponentService service) {
        super(access);
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.componentRepository = componentRepository;
        this.service = service;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/employee-components";
    }

    @Override
    protected String title() {
        return "Employee Components";
    }

    @Override
    protected String subtitle() {
        return "Extra earnings or deductions for one employee only. They are added on top of the salary structure, "
                + "are included in that employee's gross, net and payslip, and affect nobody else.";
    }

    @Override
    protected String tab() {
        return "employee-components";
    }

    @Override
    protected String formHint() {
        return "Choose the component from the Components master (create a new one there if needed). The amount is the "
                + "full month amount. A component that is already part of the employee's salary structure cannot be added "
                + "here: use Overrides on Employee Salary instead.";
    }

    @Override
    protected PayrollPermission managePermission() {
        return PayrollPermission.SALARY_ASSIGN;
    }

    @Override
    protected JpaRepository<EmployeeComponent, Long> repository() {
        return repository;
    }

    private Map<Long, EmployeeEntity> mahaitEmployees() {
        return employeeRepository.findAllMahait().stream()
                .collect(Collectors.toMap(EmployeeEntity::getEmployeeId, e -> e, (a, b) -> a, LinkedHashMap::new));
    }

    @Override
    protected List<EmployeeComponent> findAll() {
        Map<Long, EmployeeEntity> employees = mahaitEmployees();
        return repository.findAllByOrderByEmployeeIdAscEffectiveFromDesc().stream()
                .filter(c -> employees.containsKey(c.getEmployeeId())).toList();
    }

    @Override
    protected List<String> columns() {
        return List.of("Employee", "Component", "Type", "Amount", "Prorate", "From", "To", "Remarks");
    }

    @Override
    protected List<String> cells(EmployeeComponent row) {
        EmployeeEntity employee = mahaitEmployees().get(row.getEmployeeId());
        String name = employee == null ? String.valueOf(row.getEmployeeId())
                : dash(employee.getEmployeeCode()) + " - " + employee.getFullName();
        return List.of(name, row.getComponent().getCode() + " - " + row.getComponent().getName(),
                row.getComponent().getType().name(), plain(row.getAmount()), row.isProrate() ? "Yes" : "No",
                String.valueOf(row.getEffectiveFrom()), dash(row.getEffectiveTo()), dash(row.getRemarks()));
    }

    @Override
    protected List<MasterPage.Field> fields(EmployeeComponent editing) {
        boolean edit = editing != null;
        List<MasterPage.Option> employees = mahaitEmployees().values().stream()
                .map(e -> new MasterPage.Option(String.valueOf(e.getEmployeeId()),
                        dash(e.getEmployeeCode()) + " - " + e.getFullName()))
                .toList();
        List<MasterPage.Option> components = componentRepository.findAllByOrderByDisplayOrderAscIdAsc().stream()
                .filter(PayComponent::isActive)
                .map(c -> new MasterPage.Option(String.valueOf(c.getId()),
                        c.getCode() + " - " + c.getName() + " (" + c.getType() + ")"))
                .toList();
        return List.of(
                edit ? MasterPage.Field.select("employeeId", "MAHAIT employee", String.valueOf(editing.getEmployeeId()),
                        true, "Only this employee gets the component.", employees)
                        : MasterPage.Field.multiselect("employeeId", "MAHAIT employees",
                                "Hold Ctrl (or Cmd) to select several. One record is created per employee with the same "
                                        + "details; only the selected employees get the component.", employees),
                MasterPage.Field.select("componentId", "Component", edit ? String.valueOf(editing.getComponent().getId()) : "",
                        true, "From the Components master.", components),
                MasterPage.Field.number("amount", "Amount (full month)", edit ? plain(editing.getAmount()) : "", true, null),
                MasterPage.Field.checkbox("prorate", "Prorate for loss of pay", !edit || editing.isProrate(),
                        "Untick for an amount that must be paid or recovered in full."),
                MasterPage.Field.date("effectiveFrom", "Effective from", edit ? String.valueOf(editing.getEffectiveFrom()) : "",
                        true, "Applies to every month that touches the period."),
                MasterPage.Field.date("effectiveTo", "Effective to", edit && editing.getEffectiveTo() != null
                        ? String.valueOf(editing.getEffectiveTo()) : "", false, "Leave empty if it continues."),
                MasterPage.Field.text("remarks", "Remarks", edit && editing.getRemarks() != null ? editing.getRemarks() : "",
                        false, "Reason, for example project allowance approved by ..."));
    }

    /** One record per selected employee, all with the same component details. */
    @Override
    protected List<Map<String, String>> expand(Map<String, String> params, HttpServletRequest request) {
        String[] selected = request.getParameterValues("employeeId");
        List<Map<String, String>> batch = new ArrayList<>();
        if (selected != null) {
            for (String employeeId : new LinkedHashSet<>(Arrays.asList(selected))) {
                if (employeeId != null && !employeeId.isBlank()) {
                    Map<String, String> item = new LinkedHashMap<>(params);
                    item.put("employeeId", employeeId.trim());
                    batch.add(item);
                }
            }
        }
        if (batch.isEmpty()) {
            throw new IllegalArgumentException("Select at least one employee");
        }
        return batch;
    }

    @Override
    protected String describe(Map<String, String> params) {
        try {
            EmployeeEntity employee = mahaitEmployees().get(Long.valueOf(params.get("employeeId")));
            if (employee != null) {
                return dash(employee.getEmployeeCode()) + " " + employee.getFullName();
            }
        } catch (NumberFormatException ignored) {
            // fall through to the raw value
        }
        return "employee " + params.get("employeeId");
    }

    @Override
    protected EmployeeComponent newEntity() {
        return new EmployeeComponent();
    }

    @Override
    protected String idText(EmployeeComponent entity) {
        return String.valueOf(entity.getId());
    }

    @Override
    protected Long parseId(String raw) {
        return Long.valueOf(raw);
    }

    @Override
    protected void apply(EmployeeComponent row, Map<String, String> params) {
        Long employeeId = Long.valueOf(required(params, "employeeId", "Employee"));
        PayComponent component = componentRepository.findById(Long.valueOf(required(params, "componentId", "Component")))
                .orElseThrow(() -> new IllegalArgumentException("Component not found"));
        BigDecimal amount = decimal(params, "amount", "Amount", true);
        LocalDate from = date(params, "effectiveFrom", "Effective from", true);
        LocalDate to = date(params, "effectiveTo", "Effective to", false);
        // same rules as the component grid: MAHAIT only, active component, not already in the structure, no overlap
        service.check(service.load(), employeeId, component, amount, from, to, row.getId());

        row.setEmployeeId(employeeId);
        row.setComponent(component);
        row.setAmount(amount);
        row.setProrate(checked(params, "prorate"));
        row.setEffectiveFrom(from);
        row.setEffectiveTo(to);
        row.setRemarks(optional(params, "remarks"));
    }
}
