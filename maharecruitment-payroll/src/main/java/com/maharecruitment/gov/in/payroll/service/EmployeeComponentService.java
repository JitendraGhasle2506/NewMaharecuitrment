package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.StructureRule;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.StructureRuleRepository;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Rules for giving a pay component to an employee, shared by the single-record form and the component grid so both
 * accept and refuse exactly the same things.
 */
@Service
public class EmployeeComponentService {

    /** Data read once per save so a grid of many cells does not query the database for every cell. */
    public static final class Context {
        private final Map<Long, EmployeeEntity> employees = new LinkedHashMap<>();
        private final Map<Long, Set<Long>> structureComponentIds = new HashMap<>();
        private final Map<Long, List<EmployeeComponent>> existing = new HashMap<>();

        public Map<Long, EmployeeEntity> employees() {
            return employees;
        }

        /** True when the employee's salary structure already calculates the component. */
        public boolean inStructure(Long employeeId, Long componentId) {
            return structureComponentIds.getOrDefault(employeeId, Set.of()).contains(componentId);
        }

        public List<EmployeeComponent> existingFor(Long employeeId) {
            return existing.getOrDefault(employeeId, List.of());
        }
    }

    /** One cell of the grid. A null amount means "no component": an existing row of that period is switched off. */
    public record Cell(Long employeeId, Long componentId, BigDecimal amount, boolean prorate) {
    }

    public record Result(int created, int updated, int removed, List<String> skipped) {
    }

    private final EmployeeComponentRepository repository;
    private final PayrollEmployeeRepository employeeRepository;
    private final PayComponentRepository componentRepository;
    private final EmployeeSalaryRepository salaryRepository;
    private final StructureRuleRepository ruleRepository;

    public EmployeeComponentService(EmployeeComponentRepository repository, PayrollEmployeeRepository employeeRepository,
            PayComponentRepository componentRepository, EmployeeSalaryRepository salaryRepository,
            StructureRuleRepository ruleRepository) {
        this.repository = repository;
        this.employeeRepository = employeeRepository;
        this.componentRepository = componentRepository;
        this.salaryRepository = salaryRepository;
        this.ruleRepository = ruleRepository;
    }

    @Transactional(readOnly = true)
    public Context load() {
        Context context = new Context();
        for (EmployeeEntity employee : employeeRepository.findAllMahait()) {
            context.employees.putIfAbsent(employee.getEmployeeId(), employee);
        }
        Map<Long, Set<Long>> componentsByStructure = new HashMap<>();
        for (EmployeeSalary salary : salaryRepository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()) {
            if (!salary.isActive()) {
                continue;
            }
            Set<Long> ids = componentsByStructure.computeIfAbsent(salary.getStructure().getId(), structureId -> {
                Set<Long> found = new HashSet<>();
                for (StructureRule rule : ruleRepository.findByStructureIdAndActiveTrueOrderBySequenceAscIdAsc(structureId)) {
                    found.add(rule.getComponent().getId());
                }
                return found;
            });
            context.structureComponentIds.computeIfAbsent(salary.getEmployeeId(), id -> new HashSet<>()).addAll(ids);
        }
        for (EmployeeComponent row : repository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()) {
            if (row.isActive()) {
                context.existing.computeIfAbsent(row.getEmployeeId(), id -> new ArrayList<>()).add(row);
            }
        }
        return context;
    }

    /** Throws IllegalArgumentException with a plain message when the row may not be saved. */
    public void check(Context context, Long employeeId, PayComponent component, BigDecimal amount, LocalDate from,
            LocalDate to, Long selfId) {
        if (!context.employees.containsKey(employeeId)) {
            throw new IllegalArgumentException("Payroll is only for MAHAIT employees");
        }
        if (!component.isActive()) {
            throw new IllegalArgumentException("Component " + component.getCode() + " is inactive");
        }
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("Amount cannot be negative; use a DEDUCTION component for a recovery");
        }
        if (from == null) {
            throw new IllegalArgumentException("Effective from is required");
        }
        if (to != null && to.isBefore(from)) {
            throw new IllegalArgumentException("Effective to is before effective from");
        }
        if (context.structureComponentIds.getOrDefault(employeeId, Set.of()).contains(component.getId())) {
            throw new IllegalArgumentException(component.getCode() + " is already part of this employee's salary structure."
                    + " Use Overrides on Employee Salary to change its amount.");
        }
        LocalDate thisEnd = to == null ? LocalDate.MAX : to;
        for (EmployeeComponent other : context.existingFor(employeeId)) {
            if (!other.getComponent().getId().equals(component.getId())
                    || (selfId != null && selfId.equals(other.getId()))) {
                continue;
            }
            LocalDate otherEnd = other.getEffectiveTo() == null ? LocalDate.MAX : other.getEffectiveTo();
            if (!from.isAfter(otherEnd) && !other.getEffectiveFrom().isAfter(thisEnd)) {
                throw new IllegalArgumentException(component.getCode() + " is already given to this employee for "
                        + other.getEffectiveFrom() + " to " + (other.getEffectiveTo() == null ? "open" : other.getEffectiveTo())
                        + ". End that one first.");
            }
        }
    }

    /**
     * Saves a grid from one date. Months before the date keep their old amounts: a row that started earlier is ended
     * the day before and the new amount starts on the date. A row that starts on the date is updated, an unchanged
     * cell is left alone and a blank cell removes the component from the date onward. Cells that break a rule are
     * skipped and reported; the others are still saved.
     */
    @Transactional
    public Result saveGrid(List<Cell> cells, LocalDate from, LocalDate to, String remarks, String actor) {
        Context context = load();
        Map<Long, PayComponent> components = new HashMap<>();
        int created = 0;
        int updated = 0;
        int removed = 0;
        List<String> skipped = new ArrayList<>();
        for (Cell cell : cells) {
            PayComponent component = components.computeIfAbsent(cell.componentId(),
                    id -> componentRepository.findById(id).orElse(null));
            String who = label(context, cell.employeeId());
            if (component == null) {
                skipped.add(who + ": component not found");
                continue;
            }
            EmployeeComponent current = null;
            for (EmployeeComponent row : coveringRows(context, cell.employeeId(), from)) {
                if (row.getComponent().getId().equals(component.getId())) {
                    current = row;
                    break;
                }
            }
            if (cell.amount() == null) {
                if (current != null) {
                    if (current.getEffectiveFrom().isBefore(from)) {
                        current.setEffectiveTo(from.minusDays(1));
                    } else {
                        current.setActive(false);
                        context.existing.get(cell.employeeId()).remove(current);
                    }
                    current.setUpdatedBy(actor);
                    repository.save(current);
                    removed++;
                }
                continue;
            }
            try {
                if (current != null) {
                    if (current.getAmount().compareTo(cell.amount()) == 0 && current.isProrate() == cell.prorate()) {
                        continue; // nothing changed
                    }
                    LocalDate end = to != null ? to : current.getEffectiveTo();
                    if (current.getEffectiveFrom().isBefore(from)) {
                        guardLater(context, cell.employeeId(), component, from, end, current.getId());
                        check(context, cell.employeeId(), component, cell.amount(), from, end, current.getId());
                        // carry forward: months before the date keep the old amount, the new one starts on the date
                        current.setEffectiveTo(from.minusDays(1));
                        current.setUpdatedBy(actor);
                        repository.save(current);
                        EmployeeComponent next = new EmployeeComponent();
                        next.setEmployeeId(cell.employeeId());
                        next.setComponent(component);
                        next.setAmount(cell.amount());
                        next.setProrate(cell.prorate());
                        next.setEffectiveFrom(from);
                        next.setEffectiveTo(end);
                        next.setRemarks(remarks != null ? remarks : current.getRemarks());
                        next.setCreatedBy(actor);
                        next.setUpdatedBy(actor);
                        next = repository.save(next);
                        context.existing.computeIfAbsent(cell.employeeId(), id -> new ArrayList<>()).add(next);
                    } else {
                        check(context, cell.employeeId(), component, cell.amount(), current.getEffectiveFrom(), end, current.getId());
                        current.setAmount(cell.amount());
                        current.setProrate(cell.prorate());
                        current.setEffectiveTo(end);
                        if (remarks != null) {
                            current.setRemarks(remarks);
                        }
                        current.setUpdatedBy(actor);
                        repository.save(current);
                    }
                    updated++;
                } else {
                    guardLater(context, cell.employeeId(), component, from, to, null);
                    check(context, cell.employeeId(), component, cell.amount(), from, to, null);
                    EmployeeComponent row = new EmployeeComponent();
                    row.setEmployeeId(cell.employeeId());
                    row.setComponent(component);
                    row.setAmount(cell.amount());
                    row.setProrate(cell.prorate());
                    row.setEffectiveFrom(from);
                    row.setEffectiveTo(to);
                    row.setRemarks(remarks);
                    row.setCreatedBy(actor);
                    row.setUpdatedBy(actor);
                    row = repository.save(row);
                    context.existing.computeIfAbsent(cell.employeeId(), id -> new ArrayList<>()).add(row);
                    created++;
                }
            } catch (IllegalArgumentException ex) {
                skipped.add(who + " / " + component.getCode() + ": " + ex.getMessage());
            }
        }
        return new Result(created, updated, removed, skipped);
    }

    /** A later amount of the same component would be overlapped by the new one: say so in plain words. */
    private void guardLater(Context context, Long employeeId, PayComponent component, LocalDate from, LocalDate to,
            Long selfId) {
        for (EmployeeComponent other : context.existingFor(employeeId)) {
            if (!other.getComponent().getId().equals(component.getId())
                    || (selfId != null && selfId.equals(other.getId()))) {
                continue;
            }
            if (other.getEffectiveFrom().isAfter(from) && (to == null || !other.getEffectiveFrom().isAfter(to))) {
                throw new IllegalArgumentException("a later amount from " + other.getEffectiveFrom()
                        + " already exists; change that date first");
            }
        }
    }

    /** One line of the per-employee screen: is the component assigned, and with which amount. */
    public record Selection(Long componentId, boolean assigned, BigDecimal amount, boolean prorate) {
    }

    /** Rows of the employee that are in force on the date. */
    public List<EmployeeComponent> coveringRows(Context context, Long employeeId, LocalDate date) {
        List<EmployeeComponent> rows = new ArrayList<>();
        for (EmployeeComponent row : context.existingFor(employeeId)) {
            if (!row.getEffectiveFrom().isAfter(date) && (row.getEffectiveTo() == null || !row.getEffectiveTo().isBefore(date))) {
                rows.add(row);
            }
        }
        return rows;
    }

    /**
     * Saves the per-employee screen. A ticked component without a current row is added from the chosen date; a ticked
     * component that is already assigned only has its amount and proration updated (its own dates stay, they are
     * changed on the Employee components screen). An unticked component that is assigned is removed from the chosen
     * date onward: a row that started earlier is ended the day before, one that starts on or after is switched off.
     */
    @Transactional
    public Result saveForEmployee(Long employeeId, List<Selection> selections, LocalDate from, LocalDate to,
            String remarks, String actor) {
        Context context = load();
        Map<Long, PayComponent> components = new HashMap<>();
        int created = 0;
        int updated = 0;
        int removed = 0;
        List<String> skipped = new ArrayList<>();
        for (Selection selection : selections) {
            PayComponent component = components.computeIfAbsent(selection.componentId(),
                    id -> componentRepository.findById(id).orElse(null));
            if (component == null) {
                skipped.add("component " + selection.componentId() + " not found");
                continue;
            }
            EmployeeComponent current = null;
            for (EmployeeComponent row : coveringRows(context, employeeId, from)) {
                if (row.getComponent().getId().equals(component.getId())) {
                    current = row;
                    break;
                }
            }
            if (!selection.assigned()) {
                if (current != null) {
                    if (current.getEffectiveFrom().isBefore(from)) {
                        current.setEffectiveTo(from.minusDays(1));
                    } else {
                        current.setActive(false);
                        context.existing.get(employeeId).remove(current);
                    }
                    current.setUpdatedBy(actor);
                    repository.save(current);
                    removed++;
                }
                continue;
            }
            try {
                if (current != null) {
                    boolean unchanged = selection.amount() != null && current.getAmount().compareTo(selection.amount()) == 0
                            && current.isProrate() == selection.prorate();
                    if (unchanged) {
                        continue;
                    }
                    if (current.getEffectiveFrom().isBefore(from)) {
                        // carry forward: months before the chosen date keep the old amount, the new amount starts on it
                        // and then continues month after month until it is changed again
                        check(context, employeeId, component, selection.amount(), from, current.getEffectiveTo(), current.getId());
                        LocalDate originalEnd = current.getEffectiveTo();
                        current.setEffectiveTo(from.minusDays(1));
                        current.setUpdatedBy(actor);
                        repository.save(current);
                        EmployeeComponent next = new EmployeeComponent();
                        next.setEmployeeId(employeeId);
                        next.setComponent(component);
                        next.setAmount(selection.amount());
                        next.setProrate(selection.prorate());
                        next.setEffectiveFrom(from);
                        next.setEffectiveTo(originalEnd);
                        next.setRemarks(remarks != null ? remarks : current.getRemarks());
                        next.setCreatedBy(actor);
                        next.setUpdatedBy(actor);
                        next = repository.save(next);
                        context.existing.computeIfAbsent(employeeId, id -> new ArrayList<>()).add(next);
                    } else {
                        check(context, employeeId, component, selection.amount(), current.getEffectiveFrom(),
                                current.getEffectiveTo(), current.getId());
                        current.setAmount(selection.amount());
                        current.setProrate(selection.prorate());
                        current.setUpdatedBy(actor);
                        repository.save(current);
                    }
                    updated++;
                } else {
                    check(context, employeeId, component, selection.amount(), from, to, null);
                    EmployeeComponent row = new EmployeeComponent();
                    row.setEmployeeId(employeeId);
                    row.setComponent(component);
                    row.setAmount(selection.amount());
                    row.setProrate(selection.prorate());
                    row.setEffectiveFrom(from);
                    row.setEffectiveTo(to);
                    row.setRemarks(remarks);
                    row.setCreatedBy(actor);
                    row.setUpdatedBy(actor);
                    row = repository.save(row);
                    context.existing.computeIfAbsent(employeeId, id -> new ArrayList<>()).add(row);
                    created++;
                }
            } catch (IllegalArgumentException ex) {
                skipped.add(component.getCode() + ": " + ex.getMessage());
            }
        }
        return new Result(created, updated, removed, skipped);
    }

    /** A new amount for a component that comes from the salary structure; a null amount removes the override. */
    public record OverrideChange(Long componentId, BigDecimal amount) {
    }

    /** The salary in force for the employee on the date (the newest one, as payroll uses), if any. */
    @Transactional(readOnly = true)
    public java.util.Optional<EmployeeSalary> currentSalary(Long employeeId, LocalDate date) {
        for (EmployeeSalary salary : salaryRepository.findEffective(date, date)) {
            if (salary.getEmployeeId().equals(employeeId)) {
                return java.util.Optional.of(salary);
            }
        }
        return java.util.Optional.empty();
    }

    /**
     * Changes the amount of structure components for one employee by writing overrides on the employee's salary
     * (Employee Salary &gt; Overrides). Returns how many overrides were added, changed or removed.
     */
    @Transactional
    public int saveOverrides(Long employeeId, LocalDate date, List<OverrideChange> changes, String actor,
            List<String> skipped) {
        return saveOverrides(employeeId, date, changes, List.of(), actor, skipped);
    }

    /** A per employee choice whether a structure component is prorated for loss of pay. */
    public record ProrateChange(Long componentId, boolean prorate) {
    }

    @Transactional
    public int saveOverrides(Long employeeId, LocalDate date, List<OverrideChange> changes,
            List<ProrateChange> prorateChanges, String actor, List<String> skipped) {
        if (changes.isEmpty() && prorateChanges.isEmpty()) {
            return 0;
        }
        EmployeeSalary salary = currentSalary(employeeId, date).orElseThrow(() -> new IllegalArgumentException(
                "This employee has no salary assigned for " + date + ". Assign a salary on Employee Salary first."));
        Context context = load();
        int changed = 0;
        Map<String, BigDecimal> updatedOverrides = new LinkedHashMap<>(salary.getOverrides());
        for (OverrideChange change : changes) {
            PayComponent component = componentRepository.findById(change.componentId()).orElse(null);
            if (component == null || !context.inStructure(employeeId, component.getId())) {
                skipped.add("component " + change.componentId() + " is not part of this employee's salary structure");
                continue;
            }
            String code = component.getCode().toUpperCase(java.util.Locale.ROOT);
            if (change.amount() == null) {
                if (updatedOverrides.remove(code) != null) {
                    changed++;
                }
            } else if (change.amount().signum() < 0) {
                skipped.add(code + ": amount cannot be negative");
            } else {
                BigDecimal previous = updatedOverrides.get(code);
                if (previous == null || previous.compareTo(change.amount()) != 0) {
                    updatedOverrides.put(code, change.amount());
                    changed++;
                }
            }
        }
        Map<String, Boolean> updatedProrate = salary.prorateOverrideMap();
        for (ProrateChange change : prorateChanges) {
            PayComponent component = componentRepository.findById(change.componentId()).orElse(null);
            if (component == null || !context.inStructure(employeeId, component.getId())) {
                skipped.add("component " + change.componentId() + " is not part of this employee's salary structure");
                continue;
            }
            String code = component.getCode().toUpperCase(java.util.Locale.ROOT);
            if (!Boolean.valueOf(change.prorate()).equals(updatedProrate.put(code, change.prorate()))) {
                changed++;
            }
        }
        if (changed == 0) {
            return 0;
        }
        if (salary.getEffectiveFrom().isBefore(date)) {
            // carry forward: earlier months keep the old amounts, the new ones start on the date and continue
            EmployeeSalary next = new EmployeeSalary();
            next.setEmployeeId(salary.getEmployeeId());
            next.setStructure(salary.getStructure());
            next.setInputAmount(salary.getInputAmount());
            next.setCtcAmount(salary.getCtcAmount());
            next.setEffectiveFrom(date);
            next.setEffectiveTo(salary.getEffectiveTo());
            next.getOverrides().putAll(updatedOverrides);
            next.setProrateOverrideMap(updatedProrate);
            next.setBillGroupId(salary.getBillGroupId());
            next.setCreatedBy(actor);
            next.setUpdatedBy(actor);
            salary.setEffectiveTo(date.minusDays(1));
            salary.setUpdatedBy(actor);
            salary.setUpdatedDate(java.time.LocalDateTime.now());
            salaryRepository.save(salary);
            salaryRepository.save(next);
        } else {
            salary.getOverrides().clear();
            salary.getOverrides().putAll(updatedOverrides);
            salary.setProrateOverrideMap(updatedProrate);
            salary.setUpdatedBy(actor);
            salary.setUpdatedDate(java.time.LocalDateTime.now()); // a map change alone does not touch the row
            salaryRepository.save(salary);
        }
        return changed;
    }

    public String label(Context context, Long employeeId) {
        EmployeeEntity employee = context.employees.get(employeeId);
        return employee == null ? "employee " + employeeId
                : (employee.getEmployeeCode() == null ? "" : employee.getEmployeeCode() + " ") + employee.getFullName();
    }
}
