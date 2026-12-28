package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.engine.SalaryCalculator;
import com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Inputs;
import com.maharecruitment.gov.in.payroll.engine.SalaryCalculator.Rule;
import com.maharecruitment.gov.in.payroll.entity.BillGroup;
import com.maharecruitment.gov.in.payroll.entity.BillType;
import com.maharecruitment.gov.in.payroll.entity.CalcMethod;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;
import com.maharecruitment.gov.in.payroll.entity.LeavePolicy;
import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollBillDeletion;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.PayrollSlab;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.entity.StructureRule;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.LeaveBalanceRepository;
import com.maharecruitment.gov.in.payroll.repository.LeavePolicyRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollBillDeletionRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollSlabRepository;
import com.maharecruitment.gov.in.payroll.repository.StructureRuleRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAttendanceService.LeaveDay;
import com.maharecruitment.gov.in.payroll.service.PayrollAttendanceService.MonthAttendance;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Generates and moves a monthly payroll run. Every figure comes from masters (structure rules, leave types,
 * policies, settings), never from constants in this class.
 */
@Service
public class PayrollRunService {

    private static final Logger log = LoggerFactory.getLogger(PayrollRunService.class);

    /** Name of the structure without rules, used when an employee is paid only from assigned components. */
    public static final String COMPONENTS_ONLY = "Components only";

    private final PayrollRunRepository runRepository;
    private final PayrollRunEmployeeRepository runEmployeeRepository;
    private final PayrollEmployeeRepository employeeRepository;
    private final EmployeeSalaryRepository salaryRepository;
    private final EmployeeComponentRepository employeeComponentRepository;
    private final StructureRuleRepository ruleRepository;
    private final PayrollSlabRepository slabRepository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final PayrollAttendanceService attendanceService;
    private final PayrollSettingService settings;
    private final BillGroupService billGroupService;
    private final ArrearsService arrearsService;
    private final PayComponentRepository payComponentRepository;
    private final PayrollBillDeletionRepository deletionRepository;
    /** Optional: without the income tax module a bill simply carries no automatic TDS. */
    private IncomeTaxService incomeTaxService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setIncomeTaxService(IncomeTaxService incomeTaxService) {
        this.incomeTaxService = incomeTaxService;
    }

    public PayrollRunService(
            PayrollRunRepository runRepository,
            PayrollRunEmployeeRepository runEmployeeRepository,
            PayrollEmployeeRepository employeeRepository,
            EmployeeSalaryRepository salaryRepository,
            EmployeeComponentRepository employeeComponentRepository,
            StructureRuleRepository ruleRepository,
            PayrollSlabRepository slabRepository,
            PayrollLeaveTypeRepository leaveTypeRepository,
            LeavePolicyRepository leavePolicyRepository,
            LeaveBalanceRepository leaveBalanceRepository,
            PayrollAttendanceService attendanceService,
            PayrollSettingService settings,
            BillGroupService billGroupService,
            ArrearsService arrearsService,
            PayComponentRepository payComponentRepository,
            PayrollBillDeletionRepository deletionRepository) {
        this.runRepository = runRepository;
        this.runEmployeeRepository = runEmployeeRepository;
        this.employeeRepository = employeeRepository;
        this.salaryRepository = salaryRepository;
        this.employeeComponentRepository = employeeComponentRepository;
        this.ruleRepository = ruleRepository;
        this.slabRepository = slabRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.attendanceService = attendanceService;
        this.settings = settings;
        this.billGroupService = billGroupService;
        this.arrearsService = arrearsService;
        this.payComponentRepository = payComponentRepository;
        this.deletionRepository = deletionRepository;
    }

    // ------------------------------------------------------------------ generate

    /** The default regular bill of the month: every MAHAIT employee. */
    @Transactional
    public PayrollRun generate(int year, int month, String actor) {
        return generate(year, month, null, actor);
    }

    /**
     * Generates (or regenerates the draft of) the bill of a month for a bill group. Without a group this is the
     * default regular bill. The group type decides the kind of bill: Regular and Supplementary are calculated from
     * attendance and salary; Arrears pays the approved arrears of the group's employees.
     */
    @Transactional
    public PayrollRun generate(int year, int month, Long billGroupId, String actor) {
        return generate(year, month, billGroupId, actor, false);
    }

    /** {@code regenerate} replaces the existing draft/verified bill; otherwise an existing live bill blocks generation. */
    @Transactional
    public PayrollRun generate(int year, int month, Long billGroupId, String actor, boolean regenerate) {
        YearMonth yearMonth = YearMonth.of(year, month);
        LocalDate monthStart = yearMonth.atDay(1);
        LocalDate monthEnd = yearMonth.atEndOfMonth();

        BillGroup group = billGroupId == null ? null : billGroupService.require(billGroupId);
        if (group != null && !group.isActive()) {
            throw new IllegalStateException("Bill group " + group.getName() + " is inactive. Activate it first.");
        }
        BillType billType = group == null ? BillType.REGULAR : group.getBillType();

        if (billType != BillType.ARREARS && settings.isYes(PayrollSettingService.REQUIRE_MONTH_END, true)
                && !LocalDate.now().isAfter(monthEnd)) {
            throw new IllegalStateException("The month has not ended yet. Generate payroll after " + monthEnd
                    + " (setting REQUIRE_MONTH_END).");
        }

        java.util.Optional<PayrollRun> existing = runRepository.findLive(year, month, billGroupId);
        if (existing.isPresent() && !regenerate) {
            PayrollRun found = existing.get();
            throw new IllegalStateException("A bill has already been generated for "
                    + yearMonth.getMonth().getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) + " "
                    + year + (group == null ? "" : " (" + group.getName() + ")") + ": "
                    + (found.getBillNumber() == null ? "" : found.getBillNumber() + ", ") + "status " + found.getStatus()
                    + ". Open it and use Regenerate, or delete / cancel it first.");
        }
        if (regenerate && existing.isEmpty()) {
            throw new IllegalStateException("There is no bill to regenerate for this month. Generate it first.");
        }
        PayrollRun run = existing.orElseGet(() -> {
            PayrollRun created = new PayrollRun();
            created.setYear(year);
            created.setMonth(month);
            created.setBillType(billType);
            created.setBillGroup(group);
            created.setCreatedBy(actor);
            return created;
        });
        if (run.getStatus() == RunStatus.APPROVED || run.getStatus() == RunStatus.LOCKED) {
            throw new IllegalStateException("This bill is " + run.getStatus()
                    + ". Reopen it before generating again, or cancel it and generate a new one.");
        }
        run.setStatus(RunStatus.DRAFT);
        run.setUpdatedBy(actor);
        run.setDaysInMonth(yearMonth.lengthOfMonth());
        run.setSettingsSnapshot(settings.snapshot());
        run.setGeneratedAt(LocalDateTime.now());
        run.setVerifiedBy(null);
        run.setApprovedBy(null);
        run = runRepository.saveAndFlush(run);
        if (run.getBillNumber() == null) {
            run.setBillNumber(String.format("%s-%d%02d-%04d", billType.prefix(), year, month, run.getId()));
        }
        if (billType != BillType.REGULAR || group != null) {
            final Long ownId = run.getId();
            run.setReferenceRunId(runRepository.findLiveRegular(year, month, RunStatus.CANCELLED, BillType.REGULAR).stream()
                    .filter(r -> !r.getId().equals(ownId)).map(PayrollRun::getId).findFirst().orElse(null));
        }
        run.setErrorCount(0);

        // clear the earlier draft of this bill; arrears it had claimed become payable again
        runEmployeeRepository.deleteComponentsByRunId(run.getId());
        runEmployeeRepository.deleteLinesByRunId(run.getId());
        leaveBalanceRepository.deleteByRunId(run.getId());
        if (incomeTaxService != null) {
            incomeTaxService.clearRun(run.getId()); // the earlier draft's tax calculations go with it
        }
        arrearsService.release(run.getId());
        runEmployeeRepository.flush();

        int decimals = settings.getInt(PayrollSettingService.AMOUNT_DECIMALS, 0);
        boolean fixed30 = "FIXED_30".equalsIgnoreCase(settings.get(PayrollSettingService.DAYS_BASIS, "CALENDAR"));
        boolean autoAdjustAbsent = settings.isYes(PayrollSettingService.AUTO_ADJUST_ABSENT, false);
        boolean fallback = settings.isYes(PayrollSettingService.LEAVE_FALLBACK, false);
        int daysInMonth = yearMonth.lengthOfMonth();

        List<EmployeeEntity> employees = new ArrayList<>();
        for (EmployeeEntity employee : employeeRepository.findAllMahait()) {
            if (employee.getJoiningDate() != null && employee.getJoiningDate().isAfter(monthEnd)) {
                continue;
            }
            boolean active = "ACTIVE".equalsIgnoreCase(employee.getStatus());
            boolean leftInMonthOrLater = employee.getResignationDate() != null
                    && !employee.getResignationDate().isBefore(monthStart);
            if (active || leftInMonthOrLater) {
                employees.add(employee);
            }
        }
        if (group != null) {
            // HR controls who is on each bill: only the group's employees for this month
            java.util.Set<Long> members = new java.util.HashSet<>(
                    billGroupService.memberIdsForMonth(group.getId(), monthStart, monthEnd));
            if (members.isEmpty()) {
                throw new IllegalStateException("Bill group " + group.getName() + " has no employees for "
                        + monthStart.getMonth() + " " + year + ". Add employees to the group first.");
            }
            employees.removeIf(e -> !members.contains(e.getEmployeeId()));
        }
        if (billType == BillType.ARREARS) {
            arrearsService.populate(run, employees, actor);
            run.setSettingsSnapshot(truncate("Arrears bill. " + run.getSettingsSnapshot(), 990));
            return runRepository.save(run);
        }
        List<Long> ids = employees.stream().map(EmployeeEntity::getEmployeeId).toList();

        // components other live bills of the month already paid, per employee: never paid twice
        Map<Long, Map<String, String>> alreadyPaid = new HashMap<>();
        for (Object[] row : runEmployeeRepository.findPaidComponents(year, month, run.getId(), RunStatus.CANCELLED,
                BillType.ARREARS)) {
            alreadyPaid.computeIfAbsent((Long) row[0], k -> new HashMap<>())
                    .putIfAbsent(String.valueOf(row[1]).toUpperCase(Locale.ROOT), String.valueOf(row[2]));
        }
        Map<String, Long> componentIds = new HashMap<>();
        for (PayComponent component : payComponentRepository.findAll()) {
            componentIds.put(component.getCode().toUpperCase(Locale.ROOT), component.getId());
        }
        java.util.Set<Long> ledgerOwned = ids.isEmpty() ? java.util.Set.of()
                : new java.util.HashSet<>(leaveBalanceRepository.employeesWithLedger(ids, year, month, run.getId()));

        Map<Long, EmployeeSalary> salaries = new HashMap<>();
        for (EmployeeSalary salary : salaryRepository.findEffective(monthStart, monthEnd)) {
            salaries.putIfAbsent(salary.getEmployeeId(), salary); // newest effective row comes first
        }
        Map<Long, MonthAttendance> attendance = attendanceService.loadMonth(year, month, ids);
        Map<Long, List<EmployeeComponent>> extrasByEmployee = new HashMap<>();
        for (EmployeeComponent extra : employeeComponentRepository.findEffective(monthStart, monthEnd)) {
            extrasByEmployee.computeIfAbsent(extra.getEmployeeId(), id -> new ArrayList<>()).add(extra);
        }

        List<PayrollLeaveType> leaveTypes = leaveTypeRepository.findByActiveTrueOrderByPriorityAscIdAsc();
        List<LeavePolicy> policies = leavePolicyRepository.findByActiveTrue();
        Map<Long, Map<String, BigDecimal>> openings = loadOpenings(ids, year, month);

        Map<Long, List<Rule>> ruleCache = new HashMap<>();
        BiFunction<String, BigDecimal, BigDecimal> slabLookup = newSlabLookup();

        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        List<PayrollRunEmployee> processed = new ArrayList<>();
        Map<Long, List<String>> periodsOfSalary = null;
        Map<Long, List<String>> periodsOfComponents = null;
        int errors = 0;
        List<LeaveBalance> ledger = new ArrayList<>();

        for (EmployeeEntity employee : employees) {
            PayrollRunEmployee line = new PayrollRunEmployee();
            line.setRun(run);
            line.setEmployeeId(employee.getEmployeeId());
            line.setEmployeeCode(employee.getEmployeeCode());
            line.setEmployeeName(employee.getFullName());
            line.setDesignation(employee.getDesignation() != null ? employee.getDesignation().getDesignationName() : null);
            line.setDaysInMonth(daysInMonth);
            List<String> messages = new ArrayList<>();

            MonthAttendance att = attendance.get(employee.getEmployeeId());
            if (att == null) {
                att = new MonthAttendance();
                att.blank = daysInMonth;
            }
            line.setPresentDays(att.present);
            line.setWeekOffDays(att.weekOff);
            line.setHolidayDays(att.holiday);
            line.setTourDays(att.tour);
            line.setCompOffDays(att.compOff);
            line.setAbsentDays(att.absent);

            // ---- leave ledger for this employee
            Map<String, BigDecimal> opening = openings.getOrDefault(employee.getEmployeeId(), Map.of());
            Map<String, BigDecimal> addition = new LinkedHashMap<>();
            Map<String, BigDecimal> available = new LinkedHashMap<>();
            Map<String, BigDecimal> used = new LinkedHashMap<>();
            for (PayrollLeaveType type : leaveTypes) {
                if (!type.isDeductsBalance()) {
                    continue;
                }
                BigDecimal open = opening.getOrDefault(type.getCode(), BigDecimal.ZERO);
                BigDecimal add = creditFor(type.getCode(), policies, month, open);
                addition.put(type.getCode(), add);
                available.put(type.getCode(), open.add(add));
                used.put(type.getCode(), BigDecimal.ZERO);
            }

            BigDecimal adjusted = BigDecimal.ZERO;
            BigDecimal lop = BigDecimal.ZERO;
            for (LeaveDay day : att.leaveDays) {
                PayrollLeaveType type = matchLeaveType(leaveTypes, day.leaveType());
                if (type == null) {
                    lop = lop.add(BigDecimal.ONE);
                    messages.add("Leave type '" + day.leaveType() + "' on " + day.date() + " is not mapped; counted as LOP");
                } else if (!type.isDeductsBalance()) {
                    if (type.isPaid()) {
                        adjusted = adjusted.add(BigDecimal.ONE);
                    } else {
                        lop = lop.add(BigDecimal.ONE);
                    }
                } else if (take(type.getCode(), available, used)) {
                    adjusted = adjusted.add(BigDecimal.ONE);
                } else if (fallback && takeAny(leaveTypes, available, used)) {
                    adjusted = adjusted.add(BigDecimal.ONE);
                } else {
                    lop = lop.add(BigDecimal.ONE);
                    messages.add(type.getCode() + " balance exhausted on " + day.date() + "; counted as LOP");
                }
            }
            int absentLop = att.absent;
            if (autoAdjustAbsent) {
                absentLop = 0;
                for (int i = 0; i < att.absent; i++) {
                    if (takeAny(leaveTypes, available, used)) {
                        adjusted = adjusted.add(BigDecimal.ONE);
                    } else {
                        absentLop++;
                    }
                }
            }
            lop = lop.add(BigDecimal.valueOf(absentLop));
            if (absentLop > 0) {
                messages.add(absentLop + " absence day(s) counted as loss of pay");
            }

            BigDecimal paid = BigDecimal.valueOf((long) att.present + att.weekOff + att.holiday + att.tour + att.compOff)
                    .add(adjusted);
            line.setLeaveAdjustedDays(adjusted);
            line.setLopDays(lop);
            line.setPaidDays(paid);

            BigDecimal notPayable = BigDecimal.valueOf(daysInMonth).subtract(paid).subtract(lop);
            if (notPayable.signum() > 0) {
                messages.add(notPayable.stripTrailingZeros().toPlainString()
                        + " day(s) have no attendance status (before joining, after exit or month not finished)");
            }
            boolean noAttendance = att.blank >= daysInMonth;
            if (noAttendance) {
                messages.add("No attendance found for this employee in " + month + "/" + year
                        + " (not in the attendance report or not synced), so every amount is 0");
            } else if (paid.signum() == 0) {
                messages.add("No paid days");
            }
            StringBuilder leaveSummary = new StringBuilder();
            for (Map.Entry<String, BigDecimal> entry : used.entrySet()) {
                if (entry.getValue().signum() > 0) {
                    leaveSummary.append(entry.getKey()).append(' ').append(entry.getValue().stripTrailingZeros().toPlainString())
                            .append("; ");
                }
            }
            line.setLeaveSummary(leaveSummary.length() == 0 ? null : leaveSummary.toString().trim());

            for (Map.Entry<String, BigDecimal> entry : available.entrySet()) {
                if (ledgerOwned.contains(employee.getEmployeeId())) {
                    break; // another bill of this month already carries this employee's leave ledger
                }
                LeaveBalance row = new LeaveBalance();
                row.setEmployeeId(employee.getEmployeeId());
                row.setLeaveTypeCode(entry.getKey());
                row.setYear(year);
                row.setMonth(month);
                row.setOpening(opening.getOrDefault(entry.getKey(), BigDecimal.ZERO));
                row.setAddition(addition.get(entry.getKey()));
                row.setAdjusted(used.get(entry.getKey()));
                row.setClosing(entry.getValue());
                row.setSource("RUN");
                row.setRunId(run.getId());
                row.setCreatedBy(actor);
                ledger.add(row);
            }

            // ---- salary
            EmployeeSalary salary = salaries.get(employee.getEmployeeId());
            // pay can come from the salary structure, from components assigned to the employee, or both; an employee with
            // no salary row but with assigned components is paid from those components alone
            boolean hasOwnComponents = !extrasByEmployee.getOrDefault(employee.getEmployeeId(), List.of()).isEmpty();
            if (noAttendance) {
                // no attendance means no paid days: calculating anyway would leave only the fixed deductions
                line.setLineStatus("ERROR");
                errors++;
            } else if (salary == null && !hasOwnComponents) {
                line.setLineStatus("ERROR");
                if (periodsOfSalary == null) {
                    periodsOfSalary = new HashMap<>();
                    for (EmployeeSalary any : salaryRepository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()) {
                        if (any.isActive()) {
                            periodsOfSalary.computeIfAbsent(any.getEmployeeId(), id -> new ArrayList<>())
                                    .add(periodText(any.getEffectiveFrom(), any.getEffectiveTo()));
                        }
                    }
                    periodsOfComponents = new HashMap<>();
                    for (EmployeeComponent any : employeeComponentRepository.findAllByOrderByEmployeeIdAscEffectiveFromDesc()) {
                        if (any.isActive()) {
                            periodsOfComponents.computeIfAbsent(any.getEmployeeId(), id -> new ArrayList<>())
                                    .add(any.getComponent().getCode() + " " + periodText(any.getEffectiveFrom(), any.getEffectiveTo()));
                        }
                    }
                }
                messages.add("Nothing to pay: no salary and no components are assigned for this month"
                        + " Details: pay month " + monthStart + " to " + monthEnd
                        + ". Salary on file: " + String.join(", ", periodsOfSalary.getOrDefault(employee.getEmployeeId(), List.of("none")))
                        + ". Components on file: " + String.join(", ", limited(periodsOfComponents.getOrDefault(employee.getEmployeeId(), List.of("none"))))
                        + " Fix: open Employee Salary and add a salary whose dates cover " + monthStart + " to " + monthEnd
                        + " (or extend the end date of the existing one), or assign components under Employee components"
                        + " with Apply from on or before " + monthStart + ". Then click Regenerate.");
                errors++;
            } else {
                line.setStructureName(salary == null ? COMPONENTS_ONLY : salary.getStructure().getName());
                List<Rule> rules = salary == null ? List.<Rule>of()
                        : ruleCache.computeIfAbsent(salary.getStructure().getId(), id -> loadRules(id, yearMonth));
                if (salary != null && salary.getProrateOverrides() != null) {
                    Map<String, Boolean> prorateChoice = salary.prorateOverrideMap();
                    List<Rule> withChoices = new ArrayList<>();
                    for (Rule rule : rules) {
                        Boolean choice = prorateChoice.get(rule.code().toUpperCase(Locale.ROOT));
                        withChoices.add(choice == null || choice == rule.prorate() ? rule : rule.withProrate(choice));
                    }
                    rules = withChoices;
                }
                BigDecimal inputAmount = salary == null ? null : salary.getInputAmount();
                BigDecimal ctcAmount = salary == null ? null : salary.getCtcAmount();
                Map<String, BigDecimal> salaryOverrides = salary == null ? Map.<String, BigDecimal>of()
                        : normalise(salary.getOverrides());
                List<String> skipped = new ArrayList<>();
                Map<String, String> paidBefore = alreadyPaid.getOrDefault(employee.getEmployeeId(), Map.of());
                if (salary != null && rules.isEmpty() && inputAmount != null && inputAmount.signum() > 0
                        && extrasByEmployee.getOrDefault(employee.getEmployeeId(), List.of()).stream()
                                .noneMatch(x -> "BASIC".equalsIgnoreCase(x.getComponent().getCode()))) {
                    // no structure rules and nothing mapped, but a Basic amount exists: Basic alone is still paid
                    rules = List.of(new Rule("BASIC", "Basic Salary", ComponentType.EARNING, 1, true, CalcMethod.FORMULA,
                            null, List.of(), "INPUT", null, null, null, true));
                    messages.add("Basic Salary paid from the salary amount; no other components are mapped");
                }
                if (ctcAmount == null || ctcAmount.signum() <= 0) {
                    // the balancing component (and anything built on CTC) is optional: skip it instead of failing
                    List<Rule> kept = new ArrayList<>();
                    for (Rule rule : rules) {
                        if (!salaryOverrides.containsKey(rule.code()) && usesCtc(rule)) {
                            skipped.add(rule.name() + " (needs CTC, not set)");
                        } else {
                            kept.add(rule);
                        }
                    }
                    rules = kept;
                }
                if (rules.isEmpty() && !hasOwnComponents) {
                    line.setLineStatus("ERROR");
                    messages.add("Salary structure " + line.getStructureName() + " has no active rules and no components are assigned");
                    errors++;
                } else {
                    try {
                        String missing = missingBasic(rules, inputAmount, salaryOverrides);
                        if (missing != null) {
                            throw new IllegalArgumentException(missing);
                        }
                        BigDecimal base = BigDecimal.valueOf(fixed30 ? 30 : daysInMonth);
                        BigDecimal factor = paid.divide(base, 10, RoundingMode.HALF_UP).min(BigDecimal.ONE);
                        Inputs inputs = new Inputs(inputAmount, ctcAmount, salaryOverrides);
                        Map<String, BigDecimal> context = new HashMap<>();
                        context.put("DAYS_IN_MONTH", BigDecimal.valueOf(daysInMonth));
                        context.put("PAID_DAYS", paid);
                        context.put("LOP_DAYS", lop);

                        Map<String, BigDecimal> fullAmounts = new HashMap<>(SalaryCalculator.calculate(rules, inputs,
                                BigDecimal.ONE, Map.of(), context, slabLookup, decimals));
                        Map<String, BigDecimal> earnedAmounts = new HashMap<>(SalaryCalculator.calculate(rules, inputs,
                                factor, fullAmounts, context, slabLookup, decimals));
                        for (Rule rule : rules) {
                            BigDecimal ruleOverride = salaryOverrides.get(rule.code());
                            if (paidBefore.containsKey(rule.code())
                                    && earnedAmounts.getOrDefault(rule.code(), BigDecimal.ZERO).signum() != 0) {
                                // same component, same employee, same month already paid by another bill
                                skipped.add(rule.name() + " (already paid in bill " + paidBefore.get(rule.code()) + ")");
                                fullAmounts.put(rule.code(), BigDecimal.ZERO);
                                earnedAmounts.put(rule.code(), BigDecimal.ZERO);
                            } else if (ruleOverride != null && ruleOverride.signum() == 0) {
                                skipped.add(rule.name() + " (not applicable to this employee)");
                            } else if (rule.method() == CalcMethod.INPUT_MONTHLY && ruleOverride == null
                                    && earnedAmounts.getOrDefault(rule.code(), BigDecimal.ZERO).signum() == 0) {
                                skipped.add(rule.name() + " (no amount entered)");
                            }
                        }

                        for (Rule rule : rules) {
                            PayrollRunComponent component = new PayrollRunComponent();
                            component.setRunEmployee(line);
                            component.setComponentId(componentIds.get(rule.code()));
                            component.setCode(rule.code());
                            component.setName(rule.name());
                            component.setType(rule.type());
                            component.setDisplayOrder(rule.displayOrder());
                            // a structure component removed for this employee (override 0) is not shown on their payslip
                            BigDecimal ruleOverride = salaryOverrides.get(rule.code());
                            component.setShowOnPayslip(rule.showOnPayslip() && !(ruleOverride != null && ruleOverride.signum() == 0));
                            component.setFullAmount(fullAmounts.getOrDefault(rule.code(), BigDecimal.ZERO));
                            component.setEarnedAmount(earnedAmounts.getOrDefault(rule.code(), BigDecimal.ZERO));
                            component.setRuleSnapshot(describe(rule));
                            line.getComponents().add(component);
                        }
                        Extras extras = applyEmployeeComponents(
                                extrasByEmployee.getOrDefault(employee.getEmployeeId(), List.of()),
                                fullAmounts.keySet(), factor, decimals, line, messages, paidBefore, skipped, componentIds);
                        BigDecimal grossFull = SalaryCalculator.total(rules, fullAmounts, ComponentType.EARNING)
                                .add(extras.grossFull());
                        BigDecimal grossEarned = SalaryCalculator.total(rules, earnedAmounts, ComponentType.EARNING)
                                .add(extras.grossEarned());
                        BigDecimal deductions = SalaryCalculator.total(rules, earnedAmounts, ComponentType.DEDUCTION)
                                .add(extras.deduction());
                        if (incomeTaxService != null) {
                            // monthly TDS from the income tax module, on top of the deductions above
                            deductions = deductions.add(incomeTaxService.applyToLine(line, employee.getEmployeeId(),
                                    employee.getResignationDate(), yearMonth, billType, run.getId(), grossFull, grossEarned,
                                    deductions, messages, actor));
                        }
                        line.setGrossFull(grossFull);
                        line.setGrossEarned(grossEarned);
                        line.setTotalDeduction(deductions);
                        line.setNetPayable(grossEarned.subtract(deductions));
                        line.setSkippedComponents(skipped.isEmpty() ? null : truncate(String.join("; ", skipped), 590));
                        if (line.getNetPayable().signum() < 0) {
                            line.setLineStatus("ERROR");
                            messages.add("Net payable is negative");
                            errors++;
                        } else if (!messages.isEmpty()) {
                            line.setLineStatus("WARNING");
                        }
                    } catch (RuntimeException ex) {
                        log.warn("Payroll calculation failed for employeeId={}: {}", employee.getEmployeeId(), ex.getMessage());
                        line.setLineStatus("ERROR");
                        messages.add("Calculation failed: " + ex.getMessage());
                        errors++;
                    }
                }
            }
            if (noAttendance && !"ERROR".equals(line.getLineStatus())) {
                line.setLineStatus("ERROR"); // all zeros would otherwise look like a valid payslip
                errors++;
            }
            line.setMessage(truncate(String.join("; ", messages), 990));
            runEmployeeRepository.save(line);
            processed.add(line);
        }
        leaveBalanceRepository.saveAll(ledger);
        // only payable lines count: an ERROR line (no attendance, negative net, ...) must not move the run totals
        for (PayrollRunEmployee line : processed) {
            if (!"ERROR".equals(line.getLineStatus())) {
                totalGross = totalGross.add(line.getGrossEarned());
                totalNet = totalNet.add(line.getNetPayable());
            }
        }

        run.setEmployeeCount(employees.size());
        run.setErrorCount(errors);
        run.setTotalGross(totalGross);
        run.setTotalNet(totalNet);
        return runRepository.save(run);
    }

    // ------------------------------------------------------------------ workflow

    @Transactional
    public PayrollRun verify(Long runId, String actor) {
        PayrollRun run = require(runId);
        expect(run, RunStatus.DRAFT);
        if (run.getErrorCount() > 0) {
            throw new IllegalStateException("Fix the " + run.getErrorCount() + " error line(s) and regenerate before verifying.");
        }
        run.setStatus(RunStatus.VERIFIED);
        run.setVerifiedBy(actor);
        run.setUpdatedBy(actor);
        return runRepository.save(run);
    }

    @Transactional
    public PayrollRun approve(Long runId, String actor) {
        PayrollRun run = require(runId);
        expect(run, RunStatus.VERIFIED);
        run.setStatus(RunStatus.APPROVED);
        run.setApprovedBy(actor);
        run.setUpdatedBy(actor);
        return runRepository.save(run);
    }

    @Transactional
    public PayrollRun lock(Long runId, String actor) {
        PayrollRun run = require(runId);
        expect(run, RunStatus.APPROVED);
        run.setStatus(RunStatus.LOCKED);
        run.setLockedBy(actor);
        run.setLockedAt(LocalDateTime.now());
        run.setUpdatedBy(actor);
        return runRepository.save(run);
    }

    @Transactional
    public PayrollRun reopen(Long runId, String actor, String remarks) {
        PayrollRun run = require(runId);
        if (run.getStatus() == RunStatus.DRAFT) {
            throw new IllegalStateException("The run is already a draft.");
        }
        if (run.getStatus() == RunStatus.CANCELLED) {
            throw new IllegalStateException("A cancelled bill cannot be reopened. Generate a new bill instead.");
        }
        run.setStatus(RunStatus.DRAFT);
        run.setLockedBy(null);
        run.setLockedAt(null);
        run.setVerifiedBy(null);
        run.setApprovedBy(null);
        run.setRemarks(truncate("Reopened by " + actor + (remarks == null || remarks.isBlank() ? "" : ": " + remarks), 490));
        run.setUpdatedBy(actor);
        return runRepository.save(run);
    }

    // ------------------------------------------------------------------ delete / cancel

    /** What the confirmation screen shows before a bill is deleted or cancelled. */
    public record BillSummary(Long runId, String billNumber, BillType billType, String groupName, int year, int month,
            RunStatus status, int employees, BigDecimal gross, BigDecimal deductions, BigDecimal net,
            boolean canDelete, boolean canCancel) {
    }

    @Transactional(readOnly = true)
    public BillSummary summary(Long runId) {
        PayrollRun run = require(runId);
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal deductions = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        int payable = 0;
        for (PayrollRunEmployee line : runEmployeeRepository.findByRunId(runId)) {
            if (!"ERROR".equals(line.getLineStatus())) {
                gross = gross.add(line.getGrossEarned());
                deductions = deductions.add(line.getTotalDeduction());
                net = net.add(line.getNetPayable());
                payable++;
            }
        }
        boolean editable = run.getStatus() == RunStatus.DRAFT || run.getStatus() == RunStatus.VERIFIED
                || run.getStatus() == RunStatus.CANCELLED;
        boolean withdrawable = run.getStatus() == RunStatus.APPROVED || run.getStatus() == RunStatus.LOCKED;
        return new BillSummary(run.getId(), run.getBillNumber(), run.getBillType(),
                run.getBillGroup() == null ? null : run.getBillGroup().getName(), run.getYear(), run.getMonth(),
                run.getStatus(), payable, gross, deductions, net, editable, withdrawable);
    }

    /** Deletes a draft, generated or already cancelled bill. The bill is removed; what it contained is kept in the deletion history. */
    @Transactional
    public void delete(Long runId, String reason, String actor) {
        PayrollRun run = require(runId);
        if (run.getStatus() != RunStatus.DRAFT && run.getStatus() != RunStatus.VERIFIED && run.getStatus() != RunStatus.CANCELLED) {
            throw new IllegalStateException("A bill that is " + run.getStatus()
                    + " cannot be deleted directly. Use the cancellation workflow instead.");
        }
        recordWithdrawal(run, PayrollBillDeletion.DELETED, reason, actor);
        runEmployeeRepository.deleteComponentsByRunId(runId);
        runEmployeeRepository.deleteLinesByRunIdAndClear(runId); // lines were loaded for the history entry above
        leaveBalanceRepository.deleteByRunId(runId);
        if (incomeTaxService != null) {
            incomeTaxService.clearRun(runId);
        }
        arrearsService.release(runId);
        runRepository.deleteById(runId);
    }

    /** Withdraws an approved or locked bill. The bill stays for reference with status CANCELLED and counts for nothing. */
    @Transactional
    public PayrollRun cancel(Long runId, String reason, String actor) {
        PayrollRun run = require(runId);
        if (run.getStatus() != RunStatus.APPROVED && run.getStatus() != RunStatus.LOCKED) {
            throw new IllegalStateException("Only an approved or locked bill is cancelled; a " + run.getStatus()
                    + " bill is deleted instead.");
        }
        recordWithdrawal(run, PayrollBillDeletion.CANCELLED, reason, actor);
        leaveBalanceRepository.deleteByRunId(runId);
        arrearsService.release(runId);
        run.setStatus(RunStatus.CANCELLED);
        run.setCancelReason(truncate(reason.trim(), 490));
        run.setCancelledBy(actor);
        run.setCancelledAt(LocalDateTime.now());
        run.setUpdatedBy(actor);
        return runRepository.save(run);
    }

    private void recordWithdrawal(PayrollRun run, String action, String reason, String actor) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required");
        }
        BillSummary summary = summary(run.getId());
        StringBuilder details = new StringBuilder();
        for (PayrollRunEmployee line : runEmployeeRepository.findByRunId(run.getId())) {
            details.append(line.getEmployeeCode()).append(' ').append(line.getEmployeeName()).append(" | gross ")
                    .append(line.getGrossEarned().toPlainString()).append(" | deductions ")
                    .append(line.getTotalDeduction().toPlainString()).append(" | net ")
                    .append(line.getNetPayable().toPlainString()).append(" | ").append(line.getLineStatus()).append('\n');
        }
        PayrollBillDeletion entry = new PayrollBillDeletion();
        entry.setBillNumber(run.getBillNumber());
        entry.setBillType(run.getBillType());
        entry.setYear(run.getYear());
        entry.setMonth(run.getMonth());
        entry.setBillGroupName(summary.groupName());
        entry.setAction(action);
        entry.setStatusAtAction(run.getStatus().name());
        entry.setEmployeeCount(summary.employees());
        entry.setGrossAmount(summary.gross());
        entry.setTotalDeduction(summary.deductions());
        entry.setNetAmount(summary.net());
        entry.setReason(truncate(reason.trim(), 490));
        entry.setActedBy(actor);
        entry.setDetails(truncate(details.toString(), 18900));
        deletionRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public List<PayrollBillDeletion> deletionHistory() {
        return deletionRepository.findTop200ByOrderByActedAtDescIdDesc();
    }

    private PayrollRun require(Long runId) {
        return runRepository.findById(runId).orElseThrow(() -> new IllegalArgumentException("Payroll run not found"));
    }

    private static void expect(PayrollRun run, RunStatus expected) {
        if (run.getStatus() != expected) {
            throw new IllegalStateException("The run must be " + expected + " for this step; it is " + run.getStatus() + ".");
        }
    }

    // ------------------------------------------------------------------ helpers

    /**
     * Explains why a salary would calculate to zero: rules that use INPUT (for example the Basic scale) or CTC need
     * those amounts on the employee's salary, unless the components that use them are overridden for the employee.
     * Returns null when nothing is missing.
     */
    public String missingInputs(Long structureId, BigDecimal input, BigDecimal ctc, Map<String, BigDecimal> overrides) {
        return missingInputs(loadRules(structureId), input, ctc, normalise(overrides));
    }

    private String missingInputs(List<Rule> rules, BigDecimal input, BigDecimal ctc, Map<String, BigDecimal> overrides) {
        boolean needsInput = false;
        boolean needsCtc = false;
        for (Rule rule : rules) {
            if (overrides.containsKey(rule.code())) {
                continue;
            }
            java.util.Set<String> used = new java.util.HashSet<>(rule.baseCodes());
            if (rule.formula() != null && !rule.formula().isBlank()) {
                try {
                    used.addAll(com.maharecruitment.gov.in.payroll.engine.ExpressionEvaluator.variablesOf(rule.formula()));
                } catch (IllegalArgumentException ignored) {
                    // an invalid formula is reported when it is calculated
                }
            }
            needsInput |= used.contains("INPUT");
            needsCtc |= used.contains("CTC") || rule.method() == com.maharecruitment.gov.in.payroll.entity.CalcMethod.BALANCING;
        }
        List<String> problems = new ArrayList<>();
        if (needsInput && (input == null || input.signum() <= 0)) {
            problems.add("INPUT amount (for example the Basic scale) is empty, but the salary structure uses it, so Basic, DA and HRA would be 0");
        }
        if (needsCtc && (ctc == null || ctc.signum() <= 0)) {
            problems.add("CTC (Total) is empty, but the salary structure uses it for the balancing component");
        }
        return problems.isEmpty() ? null : String.join("; ", problems);
    }

    /** Basic (INPUT) is the one amount payroll cannot do without; everything else is optional. */
    private String missingBasic(List<Rule> rules, BigDecimal input, Map<String, BigDecimal> overrides) {
        for (Rule rule : rules) {
            if (overrides.containsKey(rule.code())) {
                continue;
            }
            java.util.Set<String> used = new java.util.HashSet<>(rule.baseCodes());
            if (rule.formula() != null && !rule.formula().isBlank()) {
                try {
                    used.addAll(com.maharecruitment.gov.in.payroll.engine.ExpressionEvaluator.variablesOf(rule.formula()));
                } catch (IllegalArgumentException ignored) {
                    // an invalid formula is reported when it is calculated
                }
            }
            if (used.contains("INPUT") && (input == null || input.signum() <= 0)) {
                return "Basic Salary is unavailable: the INPUT amount (Basic scale) is empty, but the salary structure uses it. "
                        + "HR must enter it before this employee can be paid";
            }
        }
        return null;
    }

    private static boolean usesCtc(Rule rule) {
        if (rule.method() == CalcMethod.BALANCING || rule.baseCodes().contains("CTC")) {
            return true;
        }
        if (rule.formula() != null && !rule.formula().isBlank()) {
            try {
                return com.maharecruitment.gov.in.payroll.engine.ExpressionEvaluator.variablesOf(rule.formula()).contains("CTC");
            } catch (IllegalArgumentException ignored) {
                return false;
            }
        }
        return false;
    }

    /** True when payroll data was edited after the run was generated, so the run no longer reflects it. */
    @Transactional(readOnly = true)
    public boolean isStale(PayrollRun run) {
        if (run.getGeneratedAt() == null || run.getStatus() == RunStatus.LOCKED) {
            return false;
        }
        LocalDateTime latest = null;
        for (LocalDateTime changed : List.of(
                nz(salaryRepository.latestChange()),
                nz(employeeComponentRepository.latestChange()),
                nz(ruleRepository.latestChange()),
                nz(leaveBalanceRepository.latestManualChange()))) {
            if (changed.isAfter(latest == null ? LocalDateTime.MIN : latest)) {
                latest = changed;
            }
        }
        return latest != null && latest.isAfter(run.getGeneratedAt());
    }

    private static LocalDateTime nz(LocalDateTime value) {
        return value == null ? LocalDateTime.MIN : value;
    }

    /** Totals of the components that belong to one employee only. */
    private record Extras(BigDecimal grossFull, BigDecimal grossEarned, BigDecimal deduction) {
    }

    /**
     * Adds the employee's own components to the run line. They sit on top of the structure: they are not part of
     * the CTC balancing, and a component the structure already calculates is skipped with a message.
     */
    private Extras applyEmployeeComponents(List<EmployeeComponent> extras, java.util.Set<String> structureCodes,
            BigDecimal factor, int decimals, PayrollRunEmployee line, List<String> messages,
            Map<String, String> paidBefore, List<String> skipped, Map<String, Long> componentIds) {
        BigDecimal grossFull = BigDecimal.ZERO;
        BigDecimal grossEarned = BigDecimal.ZERO;
        BigDecimal deduction = BigDecimal.ZERO;
        for (EmployeeComponent extra : extras) {
            String code = extra.getComponent().getCode().toUpperCase(Locale.ROOT);
            if (structureCodes.contains(code)) {
                messages.add(code + " ignored because it is already in the salary structure");
                continue;
            }
            if (paidBefore.containsKey(code)) {
                skipped.add(extra.getComponent().getName() + " (already paid in bill " + paidBefore.get(code) + ")");
                continue;
            }
            BigDecimal full = extra.getAmount().setScale(decimals, RoundingMode.HALF_UP);
            BigDecimal earned = extra.isProrate()
                    ? extra.getAmount().multiply(factor).setScale(decimals, RoundingMode.HALF_UP)
                    : full;
            PayrollRunComponent component = new PayrollRunComponent();
            component.setRunEmployee(line);
            component.setComponentId(extra.getComponent().getId());
            component.setCode(code);
            component.setName(extra.getComponent().getName());
            component.setType(extra.getComponent().getType());
            component.setDisplayOrder(extra.getComponent().getDisplayOrder());
            component.setShowOnPayslip(extra.getComponent().isShowOnPayslip());
            component.setFullAmount(full);
            component.setEarnedAmount(earned);
            component.setRuleSnapshot(truncate("EMPLOYEE_COMPONENT amount=" + extra.getAmount().toPlainString()
                    + (extra.isProrate() ? " prorate" : " no-prorate")
                    + (extra.getRemarks() == null ? "" : " remarks=" + extra.getRemarks()), 590));
            line.getComponents().add(component);
            if (extra.getComponent().getType() == ComponentType.EARNING) {
                grossFull = grossFull.add(full);
                grossEarned = grossEarned.add(earned);
            } else if (extra.getComponent().getType() == ComponentType.DEDUCTION) {
                deduction = deduction.add(earned);
            }
        }
        return new Extras(grossFull, grossEarned, deduction);
    }

    /** One line of the salary preview shown from Employee Salary. */
    public record PreviewLine(String code, String name, ComponentType type, BigDecimal amount) {
    }

    public record Preview(List<PreviewLine> lines, BigDecimal ctc, BigDecimal gross, BigDecimal deductions,
            BigDecimal net) {
    }

    /** Full month figures of an employee salary assignment (no attendance, no loss of pay). */
    @Transactional(readOnly = true)
    public Preview preview(EmployeeSalary salary) {
        List<Rule> rules = loadRules(salary.getStructure().getId());
        Inputs inputs = new Inputs(salary.getInputAmount(), salary.getCtcAmount(), normalise(salary.getOverrides()));
        int daysInMonth = YearMonth.now().lengthOfMonth();
        Map<String, BigDecimal> context = new HashMap<>();
        context.put("DAYS_IN_MONTH", BigDecimal.valueOf(daysInMonth));
        context.put("PAID_DAYS", BigDecimal.valueOf(daysInMonth));
        context.put("LOP_DAYS", BigDecimal.ZERO);
        Map<String, BigDecimal> amounts = SalaryCalculator.calculate(rules, inputs, BigDecimal.ONE, Map.of(), context,
                newSlabLookup(), settings.getInt(PayrollSettingService.AMOUNT_DECIMALS, 0));
        List<PreviewLine> lines = new ArrayList<>();
        for (Rule rule : rules) {
            lines.add(new PreviewLine(rule.code(), rule.name(), rule.type(), amounts.getOrDefault(rule.code(), BigDecimal.ZERO)));
        }
        BigDecimal gross = SalaryCalculator.total(rules, amounts, ComponentType.EARNING);
        BigDecimal deductions = SalaryCalculator.total(rules, amounts, ComponentType.DEDUCTION);
        BigDecimal ctc = SalaryCalculator.total(rules, amounts, ComponentType.EARNING, ComponentType.EMPLOYER_CONTRIBUTION);
        int decimals = settings.getInt(PayrollSettingService.AMOUNT_DECIMALS, 0);
        YearMonth now = YearMonth.now();
        for (EmployeeComponent extra : employeeComponentRepository.findEffective(now.atDay(1), now.atEndOfMonth())) {
            String code = extra.getComponent().getCode().toUpperCase(Locale.ROOT);
            if (!extra.getEmployeeId().equals(salary.getEmployeeId()) || amounts.containsKey(code)) {
                continue;
            }
            BigDecimal amount = extra.getAmount().setScale(decimals, RoundingMode.HALF_UP);
            lines.add(new PreviewLine(code, extra.getComponent().getName() + " (employee component)",
                    extra.getComponent().getType(), amount));
            if (extra.getComponent().getType() == ComponentType.EARNING) {
                gross = gross.add(amount);
                ctc = ctc.add(amount);
            } else if (extra.getComponent().getType() == ComponentType.DEDUCTION) {
                deductions = deductions.add(amount);
            }
        }
        return new Preview(lines, ctc, gross, deductions, gross.subtract(deductions));
    }

    private BiFunction<String, BigDecimal, BigDecimal> newSlabLookup() {
        Map<String, List<PayrollSlab>> slabCache = new HashMap<>();
        return (group, basis) -> {
            List<PayrollSlab> slabs = slabCache.computeIfAbsent(group == null ? "" : group.toUpperCase(Locale.ROOT),
                    g -> slabRepository.findBySlabGroupIgnoreCaseAndActiveTrueOrderByFromAmountAsc(g));
            for (PayrollSlab slab : slabs) {
                boolean aboveFrom = basis.compareTo(slab.getFromAmount()) >= 0;
                boolean belowTo = slab.getToAmount() == null || basis.compareTo(slab.getToAmount()) <= 0;
                if (aboveFrom && belowTo) {
                    return slab.getAmount();
                }
            }
            return BigDecimal.ZERO;
        };
    }

    /** Whether each rule of the structure prorates for loss of pay, by component code (the default for employees). */
    @Transactional(readOnly = true)
    public Map<String, Boolean> ruleProrate(Long structureId) {
        Map<String, Boolean> map = new HashMap<>();
        for (Rule rule : loadRules(structureId)) {
            map.put(rule.code().toUpperCase(Locale.ROOT), rule.prorate());
        }
        return map;
    }

    /** The first active structure that has rules, used for employees who have no salary structure of their own. */
    @Transactional(readOnly = true)
    public Long defaultStructureId() {
        Long first = null;
        for (StructureRule rule : ruleRepository.findAll()) {
            if (rule.isActive() && rule.getStructure().isActive()
                    && (first == null || rule.getStructure().getId() < first)) {
                first = rule.getStructure().getId();
            }
        }
        return first;
    }

    /**
     * Live figures for one employee: the salary in force on the date (or the standard structure when there is none)
     * with the typed amounts as overrides. Used by the component screens; nothing is saved.
     */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> liveForEmployee(Long employeeId, LocalDate date, Map<String, BigDecimal> typed) {
        EmployeeSalary salary = null;
        for (EmployeeSalary candidate : salaryRepository.findEffective(date, date)) {
            if (candidate.getEmployeeId().equals(employeeId)) {
                salary = candidate;
                break;
            }
        }
        Map<String, BigDecimal> overrides = new HashMap<>();
        if (salary != null) {
            overrides.putAll(salary.getOverrides());
        }
        overrides.putAll(typed);
        return liveAmounts(salary == null ? defaultStructureId() : salary.getStructure().getId(),
                salary == null ? null : salary.getInputAmount(), salary == null ? null : salary.getCtcAmount(), overrides);
    }

    /**
     * Full month amounts of every rule for the figures typed on screen, so the Assign components page can show
     * DA, HRA, PF and the CTC balance while Basic is being edited. Nothing is saved.
     */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> liveAmounts(Long structureId, BigDecimal input, BigDecimal ctc,
            Map<String, BigDecimal> overrides) {
        if (structureId == null) {
            return new HashMap<>();
        }
        List<Rule> rules = loadRules(structureId);
        int daysInMonth = YearMonth.now().lengthOfMonth();
        Map<String, BigDecimal> context = new HashMap<>();
        context.put("DAYS_IN_MONTH", BigDecimal.valueOf(daysInMonth));
        context.put("PAID_DAYS", BigDecimal.valueOf(daysInMonth));
        context.put("LOP_DAYS", BigDecimal.ZERO);
        try {
            Map<String, BigDecimal> amounts = new HashMap<>(SalaryCalculator.calculate(rules,
                    new Inputs(input, ctc, normalise(overrides)), BigDecimal.ONE, Map.of(), context, newSlabLookup(),
                    settings.getInt(PayrollSettingService.AMOUNT_DECIMALS, 0)));
            if (ctc == null || ctc.signum() == 0) {
                // no CTC on the salary: a balancing amount (CTC minus the rest) would be a meaningless 0, so the
                // screen keeps the figure it already has
                Map<String, BigDecimal> typed = normalise(overrides);
                for (Rule rule : rules) {
                    if (rule.method() == CalcMethod.BALANCING
                            && !typed.containsKey(rule.code().toUpperCase(Locale.ROOT))) {
                        amounts.remove(rule.code());
                    }
                }
            }
            return amounts;
        } catch (RuntimeException ex) {
            return new HashMap<>();
        }
    }

    private static String periodText(LocalDate from, LocalDate to) {
        return from + " to " + (to == null ? "open" : to.toString());
    }

    private static List<String> limited(List<String> items) {
        return items.size() <= 4 ? items : new ArrayList<>(items.subList(0, 4));
    }

    /** Rules of the first structure that has any, for employees who have no salary structure of their own. */
    @Transactional(readOnly = true)
    public Map<String, Rule> defaultRuleMap() {
        Long first = null;
        for (StructureRule rule : ruleRepository.findAll()) {
            if (rule.isActive() && rule.getStructure().isActive()
                    && (first == null || rule.getStructure().getId() < first)) {
                first = rule.getStructure().getId();
            }
        }
        return first == null ? new HashMap<>() : ruleMap(first);
    }

    /** The structure's rules by component code, as in force this month. */
    @Transactional(readOnly = true)
    public Map<String, Rule> ruleMap(Long structureId) {
        Map<String, Rule> map = new HashMap<>();
        for (Rule rule : loadRules(structureId)) {
            map.put(rule.code().toUpperCase(Locale.ROOT), rule);
        }
        return map;
    }

    private List<Rule> loadRules(Long structureId) {
        return loadRules(structureId, YearMonth.now());
    }

    /**
     * The rules in force for the payroll month: a rule with an effective period applies when the period touches the
     * month; when two rules of one component both apply (a policy change inside the month) the later one wins.
     */
    private List<Rule> loadRules(Long structureId, YearMonth month) {
        LocalDate monthStart = month.atDay(1);
        LocalDate monthEnd = month.atEndOfMonth();
        Map<String, StructureRule> chosen = new java.util.LinkedHashMap<>();
        for (StructureRule rule : ruleRepository.findByStructureIdAndActiveTrueOrderBySequenceAscIdAsc(structureId)) {
            if (!rule.getComponent().isActive()) {
                continue;
            }
            boolean started = rule.getEffectiveFrom() == null || !rule.getEffectiveFrom().isAfter(monthEnd);
            boolean notEnded = rule.getEffectiveTo() == null || !rule.getEffectiveTo().isBefore(monthStart);
            if (!started || !notEnded) {
                continue;
            }
            String key = rule.getComponent().getCode().toUpperCase(Locale.ROOT);
            StructureRule earlier = chosen.get(key);
            if (earlier == null || (rule.getEffectiveFrom() != null
                    && (earlier.getEffectiveFrom() == null || rule.getEffectiveFrom().isAfter(earlier.getEffectiveFrom())))) {
                chosen.put(key, rule);
            }
        }
        List<StructureRule> applicable = new ArrayList<>(chosen.values());
        applicable.sort(java.util.Comparator.comparingInt(StructureRule::getSequence));
        List<Rule> rules = new ArrayList<>();
        for (StructureRule rule : applicable) {
            rules.add(new Rule(
                    rule.getComponent().getCode().toUpperCase(Locale.ROOT),
                    rule.getComponent().getName(),
                    rule.getComponent().getType(),
                    rule.getComponent().getDisplayOrder(),
                    rule.getComponent().isShowOnPayslip(),
                    rule.getMethod(),
                    rule.getValue(),
                    Rule.splitCodes(rule.getBaseCodes()),
                    rule.getFormula(),
                    rule.getSlabGroup(),
                    rule.getMinAmount(),
                    rule.getMaxAmount(),
                    rule.isProrate(),
                    rule.getRoundingMode(),
                    rule.getRoundingScale()));
        }
        return rules;
    }

    private static Map<String, BigDecimal> normalise(Map<String, BigDecimal> overrides) {
        Map<String, BigDecimal> result = new HashMap<>();
        if (overrides != null) {
            overrides.forEach((key, value) -> {
                if (key != null && value != null) {
                    result.put(key.trim().toUpperCase(Locale.ROOT), value);
                }
            });
        }
        return result;
    }

    private Map<Long, Map<String, BigDecimal>> loadOpenings(List<Long> ids, int year, int month) {
        Map<Long, Map<String, BigDecimal>> result = new HashMap<>();
        if (ids.isEmpty()) {
            return result;
        }
        // rows come newest first per employee and leave type, so the first one seen is the latest closing
        for (LeaveBalance row : leaveBalanceRepository.findBefore(ids, year, month)) {
            result.computeIfAbsent(row.getEmployeeId(), id -> new HashMap<>())
                    .putIfAbsent(row.getLeaveTypeCode(), row.getClosing());
        }
        return result;
    }

    static BigDecimal creditFor(String code, List<LeavePolicy> policies, int month, BigDecimal opening) {
        BigDecimal credit = BigDecimal.ZERO;
        for (LeavePolicy policy : policies) {
            if (!policy.getLeaveTypeCode().equalsIgnoreCase(code)) {
                continue;
            }
            boolean due = "MONTHLY".equalsIgnoreCase(policy.getFrequency())
                    || ("YEARLY".equalsIgnoreCase(policy.getFrequency())
                            && policy.getCreditMonth() != null && policy.getCreditMonth() == month);
            if (!due) {
                continue;
            }
            BigDecimal add = policy.getCreditDays();
            if (policy.getMaxBalance() != null) {
                add = add.min(policy.getMaxBalance().subtract(opening).max(BigDecimal.ZERO));
            }
            credit = credit.add(add);
        }
        return credit;
    }

    static PayrollLeaveType matchLeaveType(List<PayrollLeaveType> types, String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String wanted = key(text);
        for (PayrollLeaveType type : types) {
            if (key(type.getCode()).equals(wanted) || key(type.getName()).equals(wanted)) {
                return type;
            }
            if (type.getAliases() != null) {
                for (String alias : type.getAliases().split(",")) {
                    if (!alias.isBlank() && key(alias).equals(wanted)) {
                        return type;
                    }
                }
            }
        }
        return null;
    }

    private static String key(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private static boolean take(String code, Map<String, BigDecimal> available, Map<String, BigDecimal> used) {
        BigDecimal left = available.get(code);
        if (left == null || left.compareTo(BigDecimal.ONE) < 0) {
            return false;
        }
        available.put(code, left.subtract(BigDecimal.ONE));
        used.merge(code, BigDecimal.ONE, BigDecimal::add);
        return true;
    }

    private static boolean takeAny(List<PayrollLeaveType> types, Map<String, BigDecimal> available,
            Map<String, BigDecimal> used) {
        for (PayrollLeaveType type : types) { // already ordered by priority
            if (type.isDeductsBalance() && take(type.getCode(), available, used)) {
                return true;
            }
        }
        return false;
    }

    private static String describe(Rule rule) {
        StringBuilder text = new StringBuilder(rule.method().name());
        if (rule.value() != null) {
            text.append(" value=").append(rule.value().stripTrailingZeros().toPlainString());
        }
        if (!rule.baseCodes().isEmpty()) {
            text.append(" base=").append(String.join("+", rule.baseCodes()));
        }
        if (rule.formula() != null && !rule.formula().isBlank()) {
            text.append(" formula=").append(rule.formula());
        }
        if (rule.min() != null) {
            text.append(" min=").append(rule.min().toPlainString());
        }
        if (rule.max() != null) {
            text.append(" max=").append(rule.max().toPlainString());
        }
        text.append(rule.prorate() ? " prorate" : " no-prorate");
        return truncate(text.toString(), 590);
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
