package com.maharecruitment.gov.in.payroll.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.entity.RunStatus;
import com.maharecruitment.gov.in.payroll.entity.CalcMethod;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.LeaveBalanceRepository;
import com.maharecruitment.gov.in.payroll.repository.LeavePolicyRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunEmployeeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollRunRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollSettingRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollSlabRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.repository.StructureRuleRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAttendanceService.LeaveDay;
import com.maharecruitment.gov.in.payroll.service.PayrollAttendanceService.MonthAttendance;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * Runs the real repositories (Hibernate on in-memory H2) and the real run service on the worked example:
 * employee A has 13 present, 6 week off, 4 holiday, 2 EL leave and 5 absent days (paid 25, LOP 5, net 36,426),
 * employee B has full attendance (net 44,436). Attendance and the employee list are the only fakes.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PayrollRunServiceIntegrationTest {

    private LocalContainerEntityManagerFactoryBean factory;
    private TransactionTemplate tx;

    private PayrollRunService service;
    private PayrollRunRepository runRepository;
    private PayrollRunEmployeeRepository runEmployeeRepository;
    private LeaveBalanceRepository leaveBalanceRepository;
    private EmployeeSalaryRepository salaryRepository;
    private SalaryStructureRepository structureRepository;
    private PayrollSettingRepository settingRepository;
    private EmployeeComponentRepository employeeComponentRepository;
    private PayrollEmployeeRepository employees;
    private StructureRuleRepository ruleRepository0;
    private PayrollAttendanceService attendanceMock;
    private PayComponentRepository componentRepository0;
    private com.maharecruitment.gov.in.payroll.repository.BillGroupRepository billGroupRepository;
    private com.maharecruitment.gov.in.payroll.repository.BillGroupMemberRepository billMemberRepository;
    private com.maharecruitment.gov.in.payroll.repository.ArrearsEntryRepository arrearsRepository;
    private com.maharecruitment.gov.in.payroll.repository.PayrollBillDeletionRepository deletionRepository;
    private BillGroupService billGroupService;
    private ArrearsService arrearsService;
    private SalaryChangeService salaryChangeService;

    private java.sql.Connection keepAlive;

    @BeforeEach
    void setUp() throws java.sql.SQLException {
        var dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:payroll_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=0", "sa", "");
        keepAlive = dataSource.getConnection();
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setPackagesToScan("com.maharecruitment.gov.in.payroll.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create");
        factory.afterPropertiesSet();

        var entityManager = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
        var repositories = new JpaRepositoryFactory(entityManager);
        tx = new TransactionTemplate(new JpaTransactionManager(factory.getObject()));

        runRepository = repositories.getRepository(PayrollRunRepository.class);
        runEmployeeRepository = repositories.getRepository(PayrollRunEmployeeRepository.class);
        leaveBalanceRepository = repositories.getRepository(LeaveBalanceRepository.class);
        salaryRepository = repositories.getRepository(EmployeeSalaryRepository.class);
        structureRepository = repositories.getRepository(SalaryStructureRepository.class);
        settingRepository = repositories.getRepository(PayrollSettingRepository.class);
        var componentRepository = repositories.getRepository(PayComponentRepository.class);
        var ruleRepository = repositories.getRepository(StructureRuleRepository.class);
        var slabRepository = repositories.getRepository(PayrollSlabRepository.class);
        var leaveTypeRepository = repositories.getRepository(PayrollLeaveTypeRepository.class);
        var policyRepository = repositories.getRepository(LeavePolicyRepository.class);
        var permissionRepository = repositories.getRepository(RolePermissionRepository.class);

        PayrollTestData testData = new PayrollTestData(componentRepository, structureRepository, ruleRepository,
                leaveTypeRepository, settingRepository, permissionRepository);
        tx.executeWithoutResult(status -> testData.insert());

        employees = mock(PayrollEmployeeRepository.class);
        when(employees.findAllMahait()).thenReturn(List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B")));

        PayrollAttendanceService attendance = mock(PayrollAttendanceService.class);
        attendanceMock = attendance;
        MonthAttendance a = new MonthAttendance();
        a.present = 13;
        a.weekOff = 6;
        a.holiday = 4;
        a.absent = 5;
        a.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        a.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "Earned Leave"));
        MonthAttendance b = new MonthAttendance();
        b.present = 16;
        b.weekOff = 8;
        b.holiday = 4;
        b.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        b.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
        when(attendance.loadMonth(anyInt(), anyInt(), any())).thenReturn(Map.of(1L, a, 2L, b));

        employeeComponentRepository = repositories.getRepository(EmployeeComponentRepository.class);
        componentRepository0 = componentRepository;
        ruleRepository0 = ruleRepository;
        billGroupRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.BillGroupRepository.class);
        billMemberRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.BillGroupMemberRepository.class);
        arrearsRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.ArrearsEntryRepository.class);
        deletionRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.PayrollBillDeletionRepository.class);
        billGroupService = new BillGroupService(billGroupRepository, billMemberRepository,
                repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.BillGroupAuditRepository.class), employees);
        arrearsService = new ArrearsService(arrearsRepository, componentRepository, runEmployeeRepository);
        service = new PayrollRunService(runRepository, runEmployeeRepository, employees, salaryRepository,
                employeeComponentRepository, ruleRepository, slabRepository, leaveTypeRepository, policyRepository, leaveBalanceRepository,
                attendance, new PayrollSettingService(settingRepository), billGroupService, arrearsService,
                componentRepository, deletionRepository);
        salaryChangeService = new SalaryChangeService(runEmployeeRepository, employees, componentRepository,
                salaryRepository, employeeComponentRepository);

        tx.executeWithoutResult(status -> {
            var structure = structureRepository.findByNameIgnoreCase("MAHAIT Standard").orElseThrow();
            for (long id : new long[] { 1L, 2L }) {
                EmployeeSalary salary = new EmployeeSalary();
                salary.setEmployeeId(id);
                salary.setStructure(structure);
                salary.setInputAmount(new BigDecimal("24407"));
                salary.setCtcAmount(new BigDecimal("51060"));
                salary.setEffectiveFrom(LocalDate.of(2026, 1, 1));
                salary.getOverrides().put("HI", new BigDecimal("424"));
                salaryRepository.save(salary);
            }
            balance(1L, "EL", "25");
            balance(1L, "CL", "1");
            balance(1L, "SL", "1");
            balance(2L, "EL", "99");
        });
    }

    @AfterEach
    void tearDown() throws java.sql.SQLException {
        try (var connection = keepAlive) {
            factory.destroy();
        }
    }

    private void balance(long employeeId, String type, String closing) {
        LeaveBalance row = new LeaveBalance();
        row.setEmployeeId(employeeId);
        row.setLeaveTypeCode(type);
        row.setYear(2026);
        row.setMonth(3);
        row.setOpening(new BigDecimal(closing));
        row.setClosing(new BigDecimal(closing));
        row.setSource("MANUAL");
        leaveBalanceRepository.save(row);
    }

    private static EmployeeEntity employee(Long id, String code, String name) {
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(id);
        employee.setEmployeeCode(code);
        employee.setFullName(name);
        employee.setRecruitmentType("MAHAIT");
        employee.setStatus("ACTIVE");
        employee.setJoiningDate(LocalDate.of(2025, 1, 1));
        return employee;
    }

    private <T> T inTx(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }

    @Test
    void generatesTheWorkedExampleAndKeepsTheLeaveLedger() {
        PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));

        assertThat(run.getDaysInMonth()).isEqualTo(30);
        assertThat(run.getEmployeeCount()).isEqualTo(2);
        assertThat(run.getErrorCount()).isZero();

        List<PayrollRunEmployee> lines = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId()));
        PayrollRunEmployee a = lines.stream().filter(l -> l.getEmployeeId() == 1L).findFirst().orElseThrow();
        PayrollRunEmployee b = lines.stream().filter(l -> l.getEmployeeId() == 2L).findFirst().orElseThrow();

        assertThat(a.getPaidDays()).isEqualByComparingTo("25");
        assertThat(a.getLopDays()).isEqualByComparingTo("5");
        assertThat(a.getLeaveAdjustedDays()).isEqualByComparingTo("2");
        assertThat(a.getGrossFull()).isEqualByComparingTo("48060");
        assertThat(a.getGrossEarned()).isEqualByComparingTo("40050");
        assertThat(a.getTotalDeduction()).isEqualByComparingTo("3624");
        assertThat(a.getNetPayable()).isEqualByComparingTo("36426");
        assertThat(a.getLineStatus()).isEqualTo("WARNING");
        assertThat(a.getLeaveSummary()).contains("EL 2");
        assertThat(a.getComponents()).extracting("code")
                .containsExactlyInAnyOrder("BASIC", "DA", "HRA", "PF_ER", "OTHER", "PF_EE", "PT", "HI");

        assertThat(b.getPaidDays()).isEqualByComparingTo("30");
        assertThat(b.getLopDays()).isEqualByComparingTo("0");
        assertThat(b.getNetPayable()).isEqualByComparingTo("44436");
        assertThat(b.getLineStatus()).isEqualTo("OK");

        assertThat(run.getTotalNet()).isEqualByComparingTo("80862");

        // ledger: opening 25 - 2 used = 23 for A, 99 - 2 = 97 for B; untouched types carry forward
        List<LeaveBalance> ledger = inTx(() -> leaveBalanceRepository.findAll()).stream()
                .filter(r -> "RUN".equals(r.getSource())).toList();
        assertThat(closing(ledger, 1L, "EL")).isEqualByComparingTo("23");
        assertThat(closing(ledger, 1L, "CL")).isEqualByComparingTo("1");
        assertThat(closing(ledger, 2L, "EL")).isEqualByComparingTo("97");
    }

    @Test
    void regeneratingReplacesTheDraftInsteadOfDuplicatingIt() {
        PayrollRun draft = inTx(() -> service.generate(2026, 4, "tester"));
        assertThatThrownBy(() -> inTx(() -> service.generate(2026, 4, "tester")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("already been generated");
        PayrollRun again = inTx(() -> service.generate(2026, 4, null, "tester", true));
        assertThat(again.getId()).isEqualTo(draft.getId());
        assertThat(inTx(() -> runEmployeeRepository.findDetailedByRunId(again.getId()))).hasSize(2);
        long runRows = inTx(() -> leaveBalanceRepository.findAll()).stream()
                .filter(r -> again.getId().equals(r.getRunId())).count();
        assertThat(runRows).isEqualTo(6); // 3 leave types x 2 employees, once
        // the second run still starts from the manual March balance, not from its own earlier draft
        List<LeaveBalance> ledger = inTx(() -> leaveBalanceRepository.findAll()).stream()
                .filter(r -> "RUN".equals(r.getSource())).toList();
        assertThat(closing(ledger, 1L, "EL")).isEqualByComparingTo("23");
    }

    @Test
    void workflowMovesDraftToLockedAndLockedRunCannotBeRegenerated() {
        PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
        assertThatThrownBy(() -> inTx(() -> service.approve(run.getId(), "x"))).isInstanceOf(IllegalStateException.class);

        assertThat(inTx(() -> service.verify(run.getId(), "hr")).getStatus()).isEqualTo(RunStatus.VERIFIED);
        assertThat(inTx(() -> service.approve(run.getId(), "cfo")).getStatus()).isEqualTo(RunStatus.APPROVED);
        PayrollRun locked = inTx(() -> service.lock(run.getId(), "admin"));
        assertThat(locked.getStatus()).isEqualTo(RunStatus.LOCKED);
        assertThat(locked.getLockedBy()).isEqualTo("admin");

        assertThatThrownBy(() -> inTx(() -> service.generate(2026, 4, null, "tester", true)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Reopen");

        assertThat(inTx(() -> service.reopen(run.getId(), "admin", "correction")).getStatus()).isEqualTo(RunStatus.DRAFT);
    }

    @Test
    void currentOrFutureMonthIsRefusedWhileTheMonthEndRuleIsOn() {
        LocalDate nextMonth = LocalDate.now().plusMonths(1);
        assertThatThrownBy(() -> inTx(() -> service.generate(nextMonth.getYear(), nextMonth.getMonthValue(), "tester")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("has not ended");
    }

    @Test
    void autoAdjustingAbsentDaysUsesBalancesByPriorityBeforeLossOfPay() {
        var setting = settingRepository.findById(PayrollSettingService.AUTO_ADJUST_ABSENT).orElseThrow();
        setting.setValue("Y");
        inTx(() -> settingRepository.save(setting));
        try {
            PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
            PayrollRunEmployee a = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId())).stream()
                    .filter(l -> l.getEmployeeId() == 1L).findFirst().orElseThrow();
            // 5 absent days covered by CL (1), SL (1) then EL (priority order CL, SL, EL): no LOP left
            assertThat(a.getLopDays()).isEqualByComparingTo("0");
            assertThat(a.getPaidDays()).isEqualByComparingTo("30");
            assertThat(a.getNetPayable()).isEqualByComparingTo("44436");
        } finally {
            setting.setValue("N");
            inTx(() -> settingRepository.save(setting));
        }
    }

    @Test
    void employeeComponentsAppearOnlyForThatEmployeeAndCountInTheirPay() {
        PayComponent project = component("PROJ_ALLOW", "Project Allowance", ComponentType.EARNING);
        PayComponent recovery = component("RECOVERY", "Recovery", ComponentType.DEDUCTION);
        PayComponent basicAgain = componentRepository0.findByCodeIgnoreCase("BASIC").orElseThrow();
        List<EmployeeComponent> created = inTx(() -> List.of(
                extra(1L, project, "3000", true),
                extra(1L, recovery, "500", false),
                extra(2L, basicAgain, "999", true)));
        try {
            PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
            List<PayrollRunEmployee> lines = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId()));
            PayrollRunEmployee a = lines.stream().filter(l -> l.getEmployeeId() == 1L).findFirst().orElseThrow();
            PayrollRunEmployee b = lines.stream().filter(l -> l.getEmployeeId() == 2L).findFirst().orElseThrow();

            // A: 25/30 paid days -> allowance 3000 becomes 2500, recovery stays 500 (not prorated)
            assertThat(a.getComponents()).extracting("code").contains("PROJ_ALLOW", "RECOVERY");
            assertThat(a.getComponents().stream().filter(c -> c.getCode().equals("PROJ_ALLOW")).findFirst().orElseThrow()
                    .getEarnedAmount()).isEqualByComparingTo("2500");
            assertThat(a.getGrossFull()).isEqualByComparingTo("51060");
            assertThat(a.getGrossEarned()).isEqualByComparingTo("42550");
            assertThat(a.getTotalDeduction()).isEqualByComparingTo("4124");
            assertThat(a.getNetPayable()).isEqualByComparingTo("38426");

            // B has neither component, and its BASIC extra is ignored because the structure already has BASIC
            assertThat(b.getComponents()).extracting("code").doesNotContain("PROJ_ALLOW", "RECOVERY");
            assertThat(b.getNetPayable()).isEqualByComparingTo("44436");
            assertThat(b.getMessage()).contains("BASIC ignored");
            assertThat(b.getLineStatus()).isEqualTo("WARNING");
        } finally {
            inTx(() -> {
                created.forEach(row -> {
                    row.setActive(false);
                    employeeComponentRepository.save(row);
                });
                return null;
            });
        }
    }

    @Test
    void inactiveOrExpiredEmployeeComponentsAreNotUsed() {
        PayComponent bonus = component("BONUS_X", "Bonus", ComponentType.EARNING);
        EmployeeComponent expired = inTx(() -> {
            EmployeeComponent row = extra(1L, bonus, "1000", true);
            row.setEffectiveTo(LocalDate.of(2026, 2, 28));
            return employeeComponentRepository.save(row);
        });
        try {
            PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
            PayrollRunEmployee a = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId())).stream()
                    .filter(l -> l.getEmployeeId() == 1L).findFirst().orElseThrow();
            assertThat(a.getComponents()).extracting("code").doesNotContain("BONUS_X");
            assertThat(a.getNetPayable()).isEqualByComparingTo("36426");
        } finally {
            expired.setActive(false);
            inTx(() -> employeeComponentRepository.save(expired));
        }
    }

    @Test
    void gridSavesDifferentComponentsAndAmountsForEachEmployeeInOneGo() {
        var grid = new EmployeeComponentService(employeeComponentRepository, employees, componentRepository0,
                salaryRepository, ruleRepository0);
        PayComponent project = component("G_PROJ", "Grid Project", ComponentType.EARNING);
        PayComponent recovery = component("G_REC", "Grid Recovery", ComponentType.DEDUCTION);
        PayComponent basic = componentRepository0.findByCodeIgnoreCase("BASIC").orElseThrow();
        LocalDate from = LocalDate.of(2026, 4, 1);
        try {
            var first = inTx(() -> grid.saveGrid(List.of(
                    new EmployeeComponentService.Cell(1L, project.getId(), new BigDecimal("3000"), true),
                    new EmployeeComponentService.Cell(1L, recovery.getId(), new BigDecimal("500"), false),
                    new EmployeeComponentService.Cell(2L, project.getId(), new BigDecimal("1500"), true),
                    new EmployeeComponentService.Cell(2L, basic.getId(), new BigDecimal("100"), true),   // already in structure
                    new EmployeeComponentService.Cell(2L, recovery.getId(), null, false)),                // blank: nothing to remove
                    from, null, "grid test", "tester"));
            assertThat(first.created()).isEqualTo(3);
            assertThat(first.updated()).isZero();
            assertThat(first.removed()).isZero();
            assertThat(first.skipped()).hasSize(1);
            assertThat(first.skipped().get(0)).contains("MH002").contains("BASIC").contains("already part");

            // a different amount per employee, and employee 1 has two components while employee 2 has one
            var effective = inTx(() -> employeeComponentRepository.findEffective(from, from.plusDays(29)));
            assertThat(effective).filteredOn(r -> r.getComponent().getCode().startsWith("G_"))
                    .extracting(EmployeeComponent::getEmployeeId, r -> r.getComponent().getCode(), r -> r.getAmount().intValue())
                    .containsExactlyInAnyOrder(
                            org.assertj.core.api.Assertions.tuple(1L, "G_PROJ", 3000),
                            org.assertj.core.api.Assertions.tuple(1L, "G_REC", 500),
                            org.assertj.core.api.Assertions.tuple(2L, "G_PROJ", 1500));

            // saving the same period again updates the amount, and a blank cell switches the row off
            var second = inTx(() -> grid.saveGrid(List.of(
                    new EmployeeComponentService.Cell(1L, project.getId(), new BigDecimal("3500"), true),
                    new EmployeeComponentService.Cell(1L, recovery.getId(), null, false)),
                    from, null, "grid test", "tester"));
            assertThat(second.created()).isZero();
            assertThat(second.updated()).isEqualTo(1);
            assertThat(second.removed()).isEqualTo(1);
            var after = inTx(() -> employeeComponentRepository.findEffective(from, from.plusDays(29)));
            assertThat(after).filteredOn(r -> r.getComponent().getCode().startsWith("G_"))
                    .extracting(EmployeeComponent::getEmployeeId, r -> r.getComponent().getCode(), r -> r.getAmount().intValue())
                    .containsExactlyInAnyOrder(
                            org.assertj.core.api.Assertions.tuple(1L, "G_PROJ", 3500),
                            org.assertj.core.api.Assertions.tuple(2L, "G_PROJ", 1500));

            // a later date carries forward: April keeps the old amount, May onward gets the new one
            var later = inTx(() -> grid.saveGrid(List.of(
                    new EmployeeComponentService.Cell(1L, project.getId(), new BigDecimal("999"), true)),
                    LocalDate.of(2026, 5, 1), null, null, "tester"));
            assertThat(later.created()).isZero();
            assertThat(later.updated()).isEqualTo(1);
            assertThat(later.skipped()).isEmpty();
            var april = inTx(() -> employeeComponentRepository.findEffective(from, from.plusDays(29)));
            assertThat(april).filteredOn(r -> r.getEmployeeId() == 1L && r.getComponent().getCode().equals("G_PROJ"))
                    .extracting(r -> r.getAmount().intValue()).containsExactly(3500);
            var may = inTx(() -> employeeComponentRepository.findEffective(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31)));
            assertThat(may).filteredOn(r -> r.getEmployeeId() == 1L && r.getComponent().getCode().equals("G_PROJ"))
                    .extracting(r -> r.getAmount().intValue()).containsExactly(999);

            // an unchanged cell is left alone
            var same = inTx(() -> grid.saveGrid(List.of(
                    new EmployeeComponentService.Cell(1L, project.getId(), new BigDecimal("999"), true)),
                    LocalDate.of(2026, 5, 1), null, null, "tester"));
            assertThat(same.created() + same.updated() + same.removed()).isZero();
        } finally {
            inTx(() -> {
                employeeComponentRepository.findAll().stream()
                        .filter(r -> r.getComponent().getCode().startsWith("G_"))
                        .forEach(r -> {
                            r.setActive(false);
                            employeeComponentRepository.save(r);
                        });
                return null;
            });
        }
    }

    @Test
    void perEmployeeScreenAssignsTicksRemovesAndEndsComponentsFromADate() {
        var svc = new EmployeeComponentService(employeeComponentRepository, employees, componentRepository0,
                salaryRepository, ruleRepository0);
        PayComponent project = component("S_PROJ", "Screen Project", ComponentType.EARNING);
        PayComponent recovery = component("S_REC", "Screen Recovery", ComponentType.DEDUCTION);
        PayComponent basic = componentRepository0.findByCodeIgnoreCase("BASIC").orElseThrow();
        LocalDate april = LocalDate.of(2026, 4, 1);
        try {
            // tick two components (and BASIC, which the structure already has)
            var first = inTx(() -> svc.saveForEmployee(1L, List.of(
                    new EmployeeComponentService.Selection(project.getId(), true, new BigDecimal("3000"), true),
                    new EmployeeComponentService.Selection(recovery.getId(), true, new BigDecimal("500"), false),
                    new EmployeeComponentService.Selection(basic.getId(), true, new BigDecimal("1"), true)),
                    april, null, "screen", "hr"));
            assertThat(first.created()).isEqualTo(2);
            assertThat(first.skipped()).singleElement().asString().contains("BASIC").contains("already part");

            // saving the screen again unchanged does nothing; unticking the recovery on its start date removes it
            var second = inTx(() -> svc.saveForEmployee(1L, List.of(
                    new EmployeeComponentService.Selection(project.getId(), true, new BigDecimal("3000"), true),
                    new EmployeeComponentService.Selection(recovery.getId(), false, null, false)),
                    april, null, null, "hr"));
            assertThat(second.created()).isZero();
            assertThat(second.updated()).isZero();
            assertThat(second.removed()).isEqualTo(1);
            assertThat(activeCodes(april)).containsExactly("S_PROJ");

            // carry forward: a new amount from July applies from July onward; April to June keep the old amount
            LocalDate july = LocalDate.of(2026, 7, 1);
            var third = inTx(() -> svc.saveForEmployee(1L, List.of(
                    new EmployeeComponentService.Selection(project.getId(), true, new BigDecimal("4000"), true)),
                    july, null, null, "hr"));
            assertThat(third.created()).isZero();
            assertThat(third.updated()).isEqualTo(1);
            assertThat(amountOn("S_PROJ", april)).isEqualByComparingTo("3000");
            assertThat(amountOn("S_PROJ", LocalDate.of(2026, 6, 1))).isEqualByComparingTo("3000");
            assertThat(amountOn("S_PROJ", july)).isEqualByComparingTo("4000");
            assertThat(amountOn("S_PROJ", LocalDate.of(2027, 3, 1))).as("still carried forward a year later")
                    .isEqualByComparingTo("4000");

            // unticking from July ends the row on 30 June: April/May/June keep it, July onward does not
            var fourth = inTx(() -> svc.saveForEmployee(1L, List.of(
                    new EmployeeComponentService.Selection(project.getId(), false, null, false)),
                    LocalDate.of(2026, 7, 1), null, null, "hr"));
            assertThat(fourth.removed()).isEqualTo(1);
            assertThat(activeCodes(april)).containsExactly("S_PROJ");
            assertThat(activeCodes(LocalDate.of(2026, 7, 1))).isEmpty();
        } finally {
            inTx(() -> {
                employeeComponentRepository.findAll().stream()
                        .filter(r -> r.getComponent().getCode().startsWith("S_"))
                        .forEach(r -> {
                            r.setActive(false);
                            employeeComponentRepository.save(r);
                        });
                return null;
            });
        }
    }

    @Test
    void aStructureComponentRemovedForOneEmployeeIsZeroAndHiddenOnTheirPayslipOnly() {
        var svc = new EmployeeComponentService(employeeComponentRepository, employees, componentRepository0,
                salaryRepository, ruleRepository0);
        PayComponent hra = componentRepository0.findByCodeIgnoreCase("HRA").orElseThrow();
        LocalDate april = LocalDate.of(2026, 4, 1);
        inTx(() -> svc.saveOverrides(1L, april, List.of(
                new EmployeeComponentService.OverrideChange(hra.getId(), BigDecimal.ZERO)), "hr", new java.util.ArrayList<>()));
        try {
            PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
            List<PayrollRunEmployee> lines = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId()));
            PayrollRunEmployee a = lines.stream().filter(l -> l.getEmployeeId() == 1L).findFirst().orElseThrow();
            PayrollRunEmployee b = lines.stream().filter(l -> l.getEmployeeId() == 2L).findFirst().orElseThrow();

            var removed = a.getComponents().stream().filter(c -> c.getCode().equals("HRA")).findFirst().orElseThrow();
            assertThat(removed.getEarnedAmount()).isEqualByComparingTo("0");
            assertThat(removed.isShowOnPayslip()).as("hidden on the payslip").isFalse();
            assertThat(a.getComponents().stream().filter(c -> c.getCode().equals("DA")).findFirst().orElseThrow().isShowOnPayslip())
                    .isTrue();
            // the other employee still has HRA, shown
            var kept = b.getComponents().stream().filter(c -> c.getCode().equals("HRA")).findFirst().orElseThrow();
            assertThat(kept.getEarnedAmount()).isEqualByComparingTo("7322");
            assertThat(kept.isShowOnPayslip()).isTrue();
        } finally {
            // ticking it again (override removed) brings the structure amount back
            inTx(() -> svc.saveOverrides(1L, april, List.of(
                    new EmployeeComponentService.OverrideChange(hra.getId(), null)), "hr", new java.util.ArrayList<>()));
        }
        PayrollRun again = inTx(() -> service.generate(2026, 4, null, "tester", true));
        var restored = inTx(() -> runEmployeeRepository.findDetailedByRunId(again.getId())).stream()
                .filter(l -> l.getEmployeeId() == 1L).findFirst().orElseThrow().getComponents().stream()
                .filter(c -> c.getCode().equals("HRA")).findFirst().orElseThrow();
        assertThat(restored.getEarnedAmount()).isGreaterThan(BigDecimal.ZERO);
        assertThat(restored.isShowOnPayslip()).isTrue();
    }

    @Test
    void structureAmountsCanBeEditedPerEmployeeAsOverridesAndResetByClearingThem() {
        var svc = new EmployeeComponentService(employeeComponentRepository, employees, componentRepository0,
                salaryRepository, ruleRepository0);
        PayComponent da = componentRepository0.findByCodeIgnoreCase("DA").orElseThrow();
        PayComponent loose = component("NOT_IN_STRUCT", "Loose", ComponentType.EARNING);
        LocalDate april = LocalDate.of(2026, 4, 1);

        // before: DA is 60% of Basic = 14,644 for employee 1
        var before = inTx(() -> service.preview(svc.currentSalary(1L, april).orElseThrow()));
        assertThat(before.lines()).filteredOn(l -> l.code().equals("DA")).singleElement()
                .satisfies(l -> assertThat(l.amount()).isEqualByComparingTo("14644"));

        List<String> skipped = new java.util.ArrayList<>();
        int changed = inTx(() -> svc.saveOverrides(1L, april, List.of(
                new EmployeeComponentService.OverrideChange(da.getId(), new BigDecimal("15000")),
                new EmployeeComponentService.OverrideChange(loose.getId(), new BigDecimal("1"))), "hr", skipped));
        try {
            assertThat(changed).isEqualTo(1);
            assertThat(skipped).singleElement().asString().contains("not part of this employee's salary structure");

            var salary = inTx(() -> svc.currentSalary(1L, april).orElseThrow());
            assertThat(salary.getOverrides().get("DA")).isEqualByComparingTo("15000");
            assertThat(inTx(() -> service.preview(svc.currentSalary(1L, april).orElseThrow())).lines())
                    .filteredOn(l -> l.code().equals("DA")).singleElement()
                    .satisfies(l -> assertThat(l.amount()).isEqualByComparingTo("15000"));
            // only this employee is affected
            assertThat(inTx(() -> svc.currentSalary(2L, april).orElseThrow()).getOverrides()).doesNotContainKey("DA");
            // carried forward from April: March keeps the old amount, every later month gets the new one
            assertThat(inTx(() -> svc.currentSalary(1L, LocalDate.of(2026, 3, 1)).orElseThrow()).getOverrides())
                    .doesNotContainKey("DA");
            assertThat(inTx(() -> svc.currentSalary(1L, LocalDate.of(2026, 11, 1)).orElseThrow()).getOverrides()
                    .get("DA")).isEqualByComparingTo("15000");

            // saving the same amount again changes nothing
            assertThat(inTx(() -> svc.saveOverrides(1L, april, List.of(
                    new EmployeeComponentService.OverrideChange(da.getId(), new BigDecimal("15000"))), "hr", new java.util.ArrayList<>())))
                    .isZero();
        } finally {
            // clearing the amount returns to the structure amount
            int reset = inTx(() -> svc.saveOverrides(1L, april, List.of(
                    new EmployeeComponentService.OverrideChange(da.getId(), null)), "hr", new java.util.ArrayList<>()));
            assertThat(reset).isEqualTo(1);
            assertThat(inTx(() -> svc.currentSalary(1L, april).orElseThrow()).getOverrides()).doesNotContainKey("DA");
        }
        assertThat(inTx(() -> service.preview(svc.currentSalary(1L, april).orElseThrow())).lines())
                .filteredOn(l -> l.code().equals("DA")).singleElement()
                .satisfies(l -> assertThat(l.amount()).isEqualByComparingTo("14644"));

        // no salary on that date: a clear message, nothing saved
        assertThatThrownBy(() -> inTx(() -> svc.saveOverrides(1L, LocalDate.of(2020, 1, 1), List.of(
                new EmployeeComponentService.OverrideChange(da.getId(), new BigDecimal("1"))), "hr", new java.util.ArrayList<>())))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("no salary assigned");
    }

    /** The amount of an employee-1 component that applies to the month starting on the date, or null. */
    private BigDecimal amountOn(String code, LocalDate monthStart) {
        return inTx(() -> employeeComponentRepository.findEffective(monthStart, monthStart.plusDays(27))).stream()
                .filter(r -> r.getEmployeeId() == 1L && r.getComponent().getCode().equals(code))
                .map(EmployeeComponent::getAmount).findFirst().orElse(null);
    }

    private List<String> activeCodes(LocalDate monthStart) {
        return inTx(() -> employeeComponentRepository.findEffective(monthStart, monthStart.plusDays(29))).stream()
                .map(r -> r.getComponent().getCode()).filter(code -> code.startsWith("S_")).toList();
    }

    @Test
    void employeeWithNoSalaryRowIsPaidFromAssignedComponentsAlone() {
        PayComponent fixedPay = component("CO_PAY", "Fixed Pay", ComponentType.EARNING);
        PayComponent recovery = component("CO_REC", "Recovery", ComponentType.DEDUCTION);
        var normalTwo = List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"));
        when(employees.findAllMahait()).thenReturn(List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"),
                employee(5L, "MH005", "Components Only"), employee(6L, "MH006", "Nothing Assigned")));
        MonthAttendance full = new MonthAttendance();
        full.present = 22;
        full.weekOff = 8;
        MonthAttendance a = new MonthAttendance();
        a.present = 13; a.weekOff = 6; a.holiday = 4; a.absent = 5;
        a.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        a.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
        MonthAttendance b = new MonthAttendance();
        b.present = 16; b.weekOff = 8; b.holiday = 4;
        b.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        b.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
        MonthAttendance sixth = new MonthAttendance();
        sixth.present = 22; sixth.weekOff = 8;
        when(attendanceMock.loadMonth(anyInt(), anyInt(), any())).thenReturn(Map.of(1L, a, 2L, b, 5L, full, 6L, sixth));
        List<EmployeeComponent> created = inTx(() -> List.of(
                employeeComponentRepository.save(extra(5L, fixedPay, "10000", true)),
                employeeComponentRepository.save(extra(5L, recovery, "500", false))));
        try {
            PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
            List<PayrollRunEmployee> lines = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId()));
            PayrollRunEmployee fifth = lines.stream().filter(l -> l.getEmployeeId() == 5L).findFirst().orElseThrow();
            PayrollRunEmployee nothing = lines.stream().filter(l -> l.getEmployeeId() == 6L).findFirst().orElseThrow();

            // no salary row and no structure: pay is exactly the assigned components, full month attendance
            assertThat(fifth.getStructureName()).isEqualTo("Components only");
            assertThat(fifth.getComponents()).extracting("code").containsExactlyInAnyOrder("CO_PAY", "CO_REC");
            assertThat(fifth.getGrossEarned()).isEqualByComparingTo("10000");
            assertThat(fifth.getTotalDeduction()).isEqualByComparingTo("500");
            assertThat(fifth.getNetPayable()).isEqualByComparingTo("9500");
            assertThat(fifth.getLineStatus()).isEqualTo("OK");

            // no salary and no components: an explicit error, not a silent zero payslip
            assertThat(nothing.getLineStatus()).isEqualTo("ERROR");
            assertThat(nothing.getMessage()).contains("Nothing to pay");
        } finally {
            when(employees.findAllMahait()).thenReturn(normalTwo);
            MonthAttendance a2 = new MonthAttendance();
            a2.present = 13; a2.weekOff = 6; a2.holiday = 4; a2.absent = 5;
            a2.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
            a2.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
            MonthAttendance b2 = new MonthAttendance();
            b2.present = 16; b2.weekOff = 8; b2.holiday = 4;
            b2.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
            b2.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
            when(attendanceMock.loadMonth(anyInt(), anyInt(), any())).thenReturn(Map.of(1L, a2, 2L, b2));
            inTx(() -> {
                created.forEach(r -> {
                    r.setActive(false);
                    employeeComponentRepository.save(r);
                });
                return null;
            });
        }
    }

    @Test
    void zeroPayCasesAreErrorsWithAReasonInsteadOfSilentZeros() {
        var normalTwo = List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"));
        when(employees.findAllMahait()).thenReturn(List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"),
                employee(3L, "MH003", "No Attendance"), employee(4L, "MH004", "No Basic")));
        var structure = structureRepository.findByNameIgnoreCase("MAHAIT Standard").orElseThrow();
        List<EmployeeSalary> added = inTx(() -> {
            EmployeeSalary noAttendance = salary(3L, structure, "24407", "51060");
            EmployeeSalary noBasic = salary(4L, structure, null, null); // Basic scale and CTC left empty
            return List.of(salaryRepository.save(noAttendance), salaryRepository.save(noBasic));
        });
        try {
            // attendance: employees 1, 2 and 4 are known, employee 3 has no row at all (as when the report omits someone)
            MonthAttendance fourth = new MonthAttendance();
            fourth.present = 22;
            fourth.weekOff = 8;
            restubAttendance(Map.of(4L, fourth));
            PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
            List<PayrollRunEmployee> lines = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId()));
            PayrollRunEmployee noAttendance = lines.stream().filter(l -> l.getEmployeeId() == 3L).findFirst().orElseThrow();
            PayrollRunEmployee noBasic = lines.stream().filter(l -> l.getEmployeeId() == 4L).findFirst().orElseThrow();

            assertThat(noAttendance.getLineStatus()).isEqualTo("ERROR");
            assertThat(noAttendance.getMessage()).contains("No attendance found");
            // no attendance: no figures at all (no stray fixed deductions), and nothing in the run totals
            assertThat(noAttendance.getComponents()).isEmpty();
            assertThat(noAttendance.getNetPayable()).isEqualByComparingTo("0");
            assertThat(run.getTotalNet()).as("totals count only payable lines (employees 1 and 2)").isEqualByComparingTo("80862");
            assertThat(run.getTotalGross()).isEqualByComparingTo("88110");
            assertThat(noBasic.getLineStatus()).isEqualTo("ERROR");
            assertThat(noBasic.getMessage()).contains("Basic Salary is unavailable");
            assertThat(run.getErrorCount()).isEqualTo(2);
            // an error line blocks verification, so zero payslips cannot slip through
            assertThatThrownBy(() -> inTx(() -> service.verify(run.getId(), "hr")))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("error line");
        } finally {
            when(employees.findAllMahait()).thenReturn(normalTwo);
            restubAttendance(Map.of());
            inTx(() -> {
                added.forEach(s -> {
                    s.setActive(false);
                    salaryRepository.save(s);
                });
                return null;
            });
        }
    }

    @Test
    void missingInputsIsReportedBeforeSavingASalaryAndSkippedWhenTheComponentIsOverridden() {
        var structure = structureRepository.findByNameIgnoreCase("MAHAIT Standard").orElseThrow();
        assertThat(service.missingInputs(structure.getId(), null, null, Map.of())).contains("INPUT").contains("CTC");
        assertThat(service.missingInputs(structure.getId(), new BigDecimal("24407"), new BigDecimal("51060"), Map.of()))
                .isNull();
        // Basic overridden for the employee: INPUT is no longer needed (DA and HRA still use BASIC, not INPUT)
        assertThat(service.missingInputs(structure.getId(), null, new BigDecimal("51060"),
                Map.of("BASIC", new BigDecimal("30000")))).isNull();
    }

    @Test
    void aRunIsMarkedStaleWhenPayrollDataChangesAfterItWasGenerated() throws Exception {
        PayrollRun run = inTx(() -> service.generate(2026, 4, "tester"));
        assertThat(inTx(() -> service.isStale(runRepository.findById(run.getId()).orElseThrow()))).isFalse();

        Thread.sleep(25);
        PayComponent bonus = component("STALE_PROBE", "Probe", ComponentType.EARNING);
        EmployeeComponent row = inTx(() -> employeeComponentRepository.save(extra(1L, bonus, "100", true)));
        try {
            assertThat(inTx(() -> service.isStale(runRepository.findById(run.getId()).orElseThrow()))).isTrue();
            PayrollRun again = inTx(() -> service.generate(2026, 4, null, "tester", true));
            assertThat(inTx(() -> service.isStale(runRepository.findById(again.getId()).orElseThrow()))).isFalse();
        } finally {
            row.setActive(false);
            inTx(() -> employeeComponentRepository.save(row));
        }
    }

    /** Attendance of employees 1 and 2 as in the worked example, plus any extra entries. */
    // ------------------------------------------------------------------ bill groups, flexible components, deletion, statement

    private static BigDecimal amountOf(PayrollRunEmployee line, String code) {
        return line.getComponents().stream().filter(c -> c.getCode().equals(code)).map(c -> c.getEarnedAmount())
                .findFirst().orElse(null);
    }

    @Test
    void basicIsPaidEvenWhenCtcAndOptionalComponentsAreMissing() {
        var normalTwo = List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"));
        when(employees.findAllMahait()).thenReturn(List.of(employee(5L, "MH005", "Basic Only")));
        var structure = structureRepository.findByNameIgnoreCase("MAHAIT Standard").orElseThrow();
        List<EmployeeSalary> added = inTx(() -> List.of(salaryRepository.save(salary(5L, structure, "30000", null))));
        try {
            MonthAttendance full = new MonthAttendance();
            full.present = 22;
            full.weekOff = 8;
            restubAttendance(Map.of(5L, full));
            PayrollRun run = inTx(() -> service.generate(2026, 11, "tester"));
            PayrollRunEmployee line = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId())).get(0);

            assertThat(line.getLineStatus()).as(line.getMessage()).isNotEqualTo("ERROR");
            assertThat(run.getErrorCount()).isZero();
            assertThat(amountOf(line, "BASIC")).isEqualByComparingTo("30000");
            assertThat(line.getNetPayable()).isPositive();
            // the balancing component needs CTC and the health insurance has no amount: skipped, not errors
            assertThat(line.getSkippedComponents()).contains("needs CTC").contains("no amount entered");
            inTx(() -> {
                service.delete(run.getId(), "Duplicate bill generated", "tester");
                return null;
            });
        } finally {
            when(employees.findAllMahait()).thenReturn(normalTwo);
            restubAttendance(Map.of());
            inTx(() -> {
                added.forEach(s -> {
                    s.setActive(false);
                    salaryRepository.save(s);
                });
                return null;
            });
        }
    }

    @Test
    void aSalaryWithoutAStructureStillPaysBasic() {
        var normalTwo = List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"));
        when(employees.findAllMahait()).thenReturn(List.of(employee(6L, "MH006", "No Structure Rules")));
        List<EmployeeSalary> added = inTx(() -> {
            var empty = new com.maharecruitment.gov.in.payroll.entity.SalaryStructure();
            empty.setName("Rules-free " + UUID.randomUUID());
            empty = structureRepository.save(empty);
            return List.of(salaryRepository.save(salary(6L, empty, "20000", null)));
        });
        try {
            MonthAttendance full = new MonthAttendance();
            full.present = 21;
            full.weekOff = 8;
            full.holiday = 1;
            restubAttendance(Map.of(6L, full));
            PayrollRun run = inTx(() -> service.generate(2026, 11, "tester"));
            PayrollRunEmployee line = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId())).get(0);
            assertThat(line.getLineStatus()).as(line.getMessage()).isNotEqualTo("ERROR");
            assertThat(amountOf(line, "BASIC")).isEqualByComparingTo("20000");
            assertThat(line.getNetPayable()).isEqualByComparingTo("20000");
            inTx(() -> {
                service.delete(run.getId(), "Amount mismatch", "tester");
                return null;
            });
        } finally {
            when(employees.findAllMahait()).thenReturn(normalTwo);
            restubAttendance(Map.of());
            inTx(() -> {
                added.forEach(s -> {
                    s.setActive(false);
                    salaryRepository.save(s);
                });
                return null;
            });
        }
    }

    @Test
    void supplementaryBillNeverPaysAComponentTwiceAndPointsBackToTheRegularBill() {
        PayrollRun regular = inTx(() -> service.generate(2026, 6, "tester"));
        assertThat(regular.getBillNumber()).startsWith("REG-202606-");
        var group = inTx(() -> {
            var created = billGroupService.save(null, "Supplementary June", com.maharecruitment.gov.in.payroll.entity.BillType.SUPPLEMENTARY,
                    null, "hr");
            var result = billGroupService.addMembers(created.getId(), List.of(1L), LocalDate.of(2026, 1, 1), null, "missed", "hr");
            assertThat(result.added()).isEqualTo(1);
            return created;
        });
        // the same employee cannot be added twice for the same period
        var again = inTx(() -> billGroupService.addMembers(group.getId(), List.of(1L), LocalDate.of(2026, 3, 1), null, null, "hr"));
        assertThat(again.added()).isZero();
        assertThat(again.skipped()).hasSize(1).first().asString().contains("overlapping");
        assertThat(inTx(() -> billGroupService.audit(group.getId()))).extracting(a -> a.getAction())
                .contains("GROUP_CREATED", "EMPLOYEE_ADDED");

        PayrollRun supplementary = inTx(() -> service.generate(2026, 6, group.getId(), "tester"));
        assertThat(supplementary.getBillType()).isEqualTo(com.maharecruitment.gov.in.payroll.entity.BillType.SUPPLEMENTARY);
        assertThat(supplementary.getBillNumber()).startsWith("SUP-202606-");
        assertThat(supplementary.getReferenceRunId()).isEqualTo(regular.getId());
        assertThat(supplementary.getEmployeeCount()).isEqualTo(1);
        PayrollRunEmployee line = inTx(() -> runEmployeeRepository.findDetailedByRunId(supplementary.getId())).get(0);
        assertThat(line.getEmployeeId()).isEqualTo(1L);
        assertThat(line.getNetPayable()).as("everything was already paid by the regular bill").isEqualByComparingTo("0");
        assertThat(line.getSkippedComponents()).contains("already paid in bill " + regular.getBillNumber());

        // the regular bill is deleted: the supplementary bill, regenerated, now pays the employee
        inTx(() -> {
            service.delete(regular.getId(), "Duplicate bill generated", "hr");
            return null;
        });
        PayrollRun repaid = inTx(() -> service.generate(2026, 6, group.getId(), "tester", true));
        assertThat(repaid.getId()).isEqualTo(supplementary.getId());
        assertThat(repaid.getTotalNet()).isPositive();
        assertThat(deletionRepository.findTop200ByOrderByActedAtDescIdDesc()).anyMatch(
                d -> regular.getBillNumber().equals(d.getBillNumber()) && d.getReason().contains("Duplicate")
                        && d.getAction().equals("DELETED") && d.getEmployeeCount() == 2 && d.getDetails().contains("MH001"));
        inTx(() -> {
            service.delete(repaid.getId(), "Duplicate bill generated", "hr");
            return null;
        });
    }

    @Test
    void arrearsAreApprovedThenPaidExactlyOnce() {
        var basic = inTx(() -> componentRepository0.findByCodeIgnoreCase("BASIC").orElseThrow());
        var group = inTx(() -> {
            var created = billGroupService.save(null, "Arrears July", com.maharecruitment.gov.in.payroll.entity.BillType.ARREARS, null, "hr");
            billGroupService.addMembers(created.getId(), List.of(1L), LocalDate.of(2026, 1, 1), null, null, "hr");
            return created;
        });
        var other = inTx(() -> {
            var created = billGroupService.save(null, "Arrears July second", com.maharecruitment.gov.in.payroll.entity.BillType.ARREARS, null, "hr");
            billGroupService.addMembers(created.getId(), List.of(1L), LocalDate.of(2026, 1, 1), null, null, "hr");
            return created;
        });
        var entry = inTx(() -> arrearsService.create(1L, basic.getId(), LocalDate.of(2026, 3, 15), LocalDate.of(2026, 5, 1),
                new BigDecimal("1000"), null, "Revision", "hr"));
        assertThat(entry.getMonths()).isEqualTo(3);
        assertThat(entry.getAmount()).isEqualByComparingTo("3000");
        assertThat(entry.getCalcDetails()).contains("3 month(s)");

        assertThatThrownBy(() -> inTx(() -> service.generate(2026, 7, group.getId(), "tester")))
                .hasMessageContaining("No approved");   // pending arrears are not paid
        inTx(() -> arrearsService.approve(entry.getId(), "admin"));

        PayrollRun bill = inTx(() -> service.generate(2026, 7, group.getId(), "tester"));
        assertThat(bill.getBillNumber()).startsWith("ARR-202607-");
        assertThat(bill.getEmployeeCount()).isEqualTo(1);
        assertThat(bill.getTotalNet()).isEqualByComparingTo("3000");
        PayrollRunEmployee line = inTx(() -> runEmployeeRepository.findDetailedByRunId(bill.getId())).get(0);
        assertThat(line.getComponents()).hasSize(1);
        assertThat(line.getComponents().get(0).getName()).contains("arrears");
        assertThat(arrearsRepository.findById(entry.getId()).orElseThrow().getPaidRunId()).isEqualTo(bill.getId());

        // regenerating the same bill does not double the amount; another arrears bill finds nothing left to pay
        assertThat(inTx(() -> service.generate(2026, 7, group.getId(), "tester", true)).getTotalNet()).isEqualByComparingTo("3000");
        assertThatThrownBy(() -> inTx(() -> service.generate(2026, 7, other.getId(), "tester")))
                .hasMessageContaining("No approved");

        // deleting the bill frees the arrears so they can be paid by a corrected bill
        inTx(() -> {
            service.delete(bill.getId(), "Incorrect employee selection", "hr");
            return null;
        });
        assertThat(arrearsRepository.findById(entry.getId()).orElseThrow().getPaidRunId()).isNull();
        inTx(() -> {
            arrearsService.reject(entry.getId(), "admin");
            return null;
        });
    }

    @Test
    void draftBillsAreDeletedWithAReasonAndApprovedBillsAreCancelled() {
        PayrollRun bill = inTx(() -> service.generate(2026, 8, "tester"));
        var summary = inTx(() -> service.summary(bill.getId()));
        assertThat(summary.canDelete()).isTrue();
        assertThat(summary.canCancel()).isFalse();
        assertThat(summary.employees()).isEqualTo(2);
        assertThat(summary.gross()).isPositive();
        assertThat(summary.net()).isEqualByComparingTo(summary.gross().subtract(summary.deductions()));

        assertThatThrownBy(() -> inTx(() -> {
            service.delete(bill.getId(), "  ", "hr");
            return null;
        })).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reason");

        inTx(() -> service.verify(bill.getId(), "hr"));
        inTx(() -> service.approve(bill.getId(), "admin"));
        assertThatThrownBy(() -> inTx(() -> {
            service.delete(bill.getId(), "Amount mismatch", "hr");
            return null;
        })).isInstanceOf(IllegalStateException.class).hasMessageContaining("cancellation");
        assertThat(inTx(() -> service.summary(bill.getId())).canCancel()).isTrue();

        PayrollRun cancelled = inTx(() -> service.cancel(bill.getId(), "Amount mismatch", "admin"));
        assertThat(cancelled.getStatus()).isEqualTo(RunStatus.CANCELLED);
        assertThat(cancelled.getCancelReason()).isEqualTo("Amount mismatch");
        assertThat(deletionRepository.findTop200ByOrderByActedAtDescIdDesc()).anyMatch(
                d -> bill.getBillNumber().equals(d.getBillNumber()) && d.getAction().equals("CANCELLED"));
        assertThatThrownBy(() -> inTx(() -> service.reopen(bill.getId(), "hr", null)))
                .hasMessageContaining("cancelled");

        // a cancelled bill can be removed from the list too; the deletion history keeps both actions
        assertThat(inTx(() -> service.summary(bill.getId())).canDelete()).isTrue();
        inTx(() -> {
            service.delete(bill.getId(), "Duplicate bill generated", "hr");
            return null;
        });
        assertThat(inTx(() -> runRepository.findById(bill.getId()))).isEmpty();
        assertThat(deletionRepository.findTop200ByOrderByActedAtDescIdDesc()).anyMatch(
                d -> bill.getBillNumber().equals(d.getBillNumber()) && d.getAction().equals("DELETED")
                        && "CANCELLED".equals(d.getStatusAtAction()));

        // HR corrects the data and generates the month again: a new bill, the cancelled one counts for nothing
        PayrollRun fresh = inTx(() -> service.generate(2026, 8, "tester"));
        assertThat(fresh.getId()).isNotEqualTo(bill.getId());
        assertThat(fresh.getStatus()).isEqualTo(RunStatus.DRAFT);
        inTx(() -> {
            service.delete(fresh.getId(), "Duplicate bill generated", "hr");
            return null;
        });
    }

    @Test
    void salaryChangeStatementComparesComponentsByMasterIdAndIgnoresCancelledBills() {
        PayrollRun previous = inTx(() -> service.generate(2026, 9, "tester"));
        // October: Asha has no leave without pay any more, so her paid days and pay go up
        MonthAttendance better = new MonthAttendance();
        better.present = 21;
        better.weekOff = 8;
        better.holiday = 2;
        MonthAttendance same = new MonthAttendance();
        same.present = 17;
        same.weekOff = 8;
        same.holiday = 4;
        same.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        same.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
        when(attendanceMock.loadMonth(anyInt(), anyInt(), any())).thenReturn(Map.of(1L, better, 2L, same));
        PayrollRun current;
        try {
            current = inTx(() -> service.generate(2026, 10, "tester"));
        } finally {
            restubAttendance(Map.of());
        }

        var statement = inTx(() -> salaryChangeService.compare(2026, 10, true));
        assertThat(statement.currentAvailable()).isTrue();
        assertThat(statement.previousAvailable()).isTrue();
        var asha = statement.employees().stream().filter(e -> e.employeeId() == 1L).findFirst().orElseThrow();
        assertThat(asha.netDifference()).isPositive();
        assertThat(asha.percentChange()).isPositive();
        assertThat(asha.reason()).contains("Paid days 25 to 31").contains("Days in month 30 to 31");
        assertThat(asha.rows()).anyMatch(r -> r.code().equals("BASIC") && r.componentId() != null
                && r.change().equals(SalaryChangeService.INCREASED) && r.difference().signum() > 0);
        assertThat(asha.previousEarnings()).isLessThan(asha.currentEarnings());
        assertThat(statement.employees()).as("an employee whose pay did not change is left out").noneMatch(e -> e.employeeId() == 2L);
        assertThat(inTx(() -> salaryChangeService.compare(2026, 10, false)).employees()).anyMatch(e -> e.employeeId() == 2L);

        // a cancelled previous bill is not a finalized payroll value
        inTx(() -> service.verify(previous.getId(), "hr"));
        inTx(() -> service.approve(previous.getId(), "admin"));
        inTx(() -> service.cancel(previous.getId(), "Incorrect salary calculation", "admin"));
        var withoutPrevious = inTx(() -> salaryChangeService.compare(2026, 10, true));
        assertThat(withoutPrevious.previousAvailable()).isFalse();
        assertThat(withoutPrevious.message()).contains("not available");
        assertThat(withoutPrevious.employees()).isEmpty();
        assertThat(inTx(() -> salaryChangeService.compare(2026, 3, true)).currentAvailable()).isFalse();
        inTx(() -> {
            service.delete(current.getId(), "Amount mismatch", "hr");
            return null;
        });
    }

    @Test
    void checkboxSyncAttachesCheckedAndDetachesUncheckedEmployees() {
        var group = inTx(() -> billGroupService.save(null, "Checklist group", com.maharecruitment.gov.in.payroll.entity.BillType.REGULAR, null, "hr"));
        var first = inTx(() -> billGroupService.sync(group.getId(), List.of(1L, 2L), List.of(1L), LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 1), "hr"));
        assertThat(first.attached()).isEqualTo(1);
        assertThat(first.detached()).isZero();
        assertThat(inTx(() -> billGroupService.currentMemberIds(group.getId()))).containsExactly(1L);
        // untick 1, tick 2
        var second = inTx(() -> billGroupService.sync(group.getId(), List.of(1L, 2L), List.of(2L), LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 1), "hr"));
        assertThat(second.attached()).isEqualTo(1);
        assertThat(second.detached()).isEqualTo(1);
        assertThat(inTx(() -> billGroupService.currentMemberIds(group.getId()))).containsExactly(2L);
        assertThat(inTx(() -> billGroupService.audit(group.getId()))).extracting(a -> a.getAction())
                .contains("EMPLOYEE_ADDED", "EMPLOYEE_REMOVED");
    }

    private void restubAttendance(Map<Long, MonthAttendance> extra) {
        MonthAttendance a = new MonthAttendance();
        a.present = 13; a.weekOff = 6; a.holiday = 4; a.absent = 5;
        a.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        a.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "Earned Leave"));
        MonthAttendance b = new MonthAttendance();
        b.present = 16; b.weekOff = 8; b.holiday = 4;
        b.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 6), "EL"));
        b.leaveDays.add(new LeaveDay(LocalDate.of(2026, 4, 7), "EL"));
        Map<Long, MonthAttendance> all = new java.util.HashMap<>(extra);
        all.put(1L, a);
        all.put(2L, b);
        when(attendanceMock.loadMonth(anyInt(), anyInt(), any())).thenReturn(all);
    }

    private static EmployeeSalary salary(long employeeId, com.maharecruitment.gov.in.payroll.entity.SalaryStructure structure,
            String input, String ctc) {
        EmployeeSalary salary = new EmployeeSalary();
        salary.setEmployeeId(employeeId);
        salary.setStructure(structure);
        salary.setInputAmount(input == null ? null : new BigDecimal(input));
        salary.setCtcAmount(ctc == null ? null : new BigDecimal(ctc));
        salary.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        return salary;
    }

    private PayComponent component(String code, String name, ComponentType type) {
        return inTx(() -> {
            PayComponent component = new PayComponent();
            component.setCode(code);
            component.setName(name);
            component.setType(type);
            component.setDisplayOrder(90);
            return componentRepository0.save(component);
        });
    }

    private EmployeeComponent extra(long employeeId, PayComponent component, String amount, boolean prorate) {
        EmployeeComponent row = new EmployeeComponent();
        row.setEmployeeId(employeeId);
        row.setComponent(component);
        row.setAmount(new BigDecimal(amount));
        row.setProrate(prorate);
        row.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        return employeeComponentRepository.save(row);
    }

    private static BigDecimal closing(List<LeaveBalance> ledger, long employeeId, String type) {
        return ledger.stream()
                .filter(r -> r.getEmployeeId() == employeeId && r.getLeaveTypeCode().equals(type))
                .map(LeaveBalance::getClosing).findFirst().orElseThrow();
    }

    private com.maharecruitment.gov.in.payroll.entity.StructureRule addRule(
            com.maharecruitment.gov.in.payroll.entity.SalaryStructure structure, String code, CalcMethod method,
            String value, String bases, int sequence, LocalDate from, LocalDate to) {
        var rule = new com.maharecruitment.gov.in.payroll.entity.StructureRule();
        rule.setStructure(structure);
        rule.setComponent(componentRepository0.findByCodeIgnoreCase(code).orElseThrow());
        rule.setMethod(method);
        rule.setValue(value == null ? null : new BigDecimal(value));
        rule.setBaseCodes(bases);
        rule.setSequence(sequence);
        rule.setEffectiveFrom(from);
        rule.setEffectiveTo(to);
        return ruleRepository0.save(rule);
    }

    @Test
    void differentStructuresAndPolicyChangesByEffectiveDate() {
        var normalTwo = List.of(employee(1L, "MH001", "Asha A"), employee(2L, "MH002", "Bharat B"));
        when(employees.findAllMahait()).thenReturn(List.of(employee(7L, "MH007", "Structure A"), employee(8L, "MH008", "Policy Change")));
        List<EmployeeSalary> added = inTx(() -> {
            // structure A: DA 60%, HRA 30%
            var a = new com.maharecruitment.gov.in.payroll.entity.SalaryStructure();
            a.setName("Struct A " + UUID.randomUUID());
            a = structureRepository.save(a);
            addRule(a, "BASIC", CalcMethod.FORMULA, null, null, 10, null, null).setFormula("INPUT"); // saved rule is managed
            addRule(a, "DA", CalcMethod.PERCENT_OF_COMPONENTS, "60", "BASIC", 20, null, null);
            addRule(a, "HRA", CalcMethod.PERCENT_OF_COMPONENTS, "30", "BASIC", 30, null, null);
            // structure B: DA 50% until 31 Oct 2026, then DA 55% (policy change); HRA 24%
            var b = new com.maharecruitment.gov.in.payroll.entity.SalaryStructure();
            b.setName("Struct B " + UUID.randomUUID());
            b = structureRepository.save(b);
            addRule(b, "BASIC", CalcMethod.FORMULA, null, null, 10, null, null).setFormula("INPUT");
            addRule(b, "DA", CalcMethod.PERCENT_OF_COMPONENTS, "50", "BASIC", 20, null, LocalDate.of(2026, 10, 31));
            addRule(b, "DA", CalcMethod.PERCENT_OF_COMPONENTS, "55", "BASIC", 20, LocalDate.of(2026, 11, 1), null);
            addRule(b, "HRA", CalcMethod.PERCENT_OF_COMPONENTS, "24", "BASIC", 30, null, null);
            return List.of(salaryRepository.save(salary(7L, a, "20000", null)), salaryRepository.save(salary(8L, b, "20000", null)));
        });
        try {
            MonthAttendance full = new MonthAttendance();
            full.present = 22;
            full.weekOff = 8;
            restubAttendance(Map.of(7L, full, 8L, full));

            PayrollRun november = inTx(() -> service.generate(2026, 11, "tester"));
            var lines = inTx(() -> runEmployeeRepository.findDetailedByRunId(november.getId()));
            var structureA = lines.stream().filter(l -> l.getEmployeeId() == 7L).findFirst().orElseThrow();
            var structureB = lines.stream().filter(l -> l.getEmployeeId() == 8L).findFirst().orElseThrow();
            assertThat(amountOf(structureA, "DA")).isEqualByComparingTo("12000"); // 60%
            assertThat(amountOf(structureA, "HRA")).isEqualByComparingTo("6000"); // 30%
            assertThat(amountOf(structureB, "DA")).isEqualByComparingTo("11000"); // 55% from 1 Nov 2026
            assertThat(amountOf(structureB, "HRA")).isEqualByComparingTo("4800"); // 24%
            inTx(() -> {
                service.delete(november.getId(), "Duplicate bill generated", "tester");
                return null;
            });

            MonthAttendance fullOctober = new MonthAttendance();
            fullOctober.present = 23;
            fullOctober.weekOff = 8; // October has 31 days
            restubAttendance(Map.of(7L, fullOctober, 8L, fullOctober));
            PayrollRun october = inTx(() -> service.generate(2026, 10, "tester"));
            var octLines = inTx(() -> runEmployeeRepository.findDetailedByRunId(october.getId()));
            var octB = octLines.stream().filter(l -> l.getEmployeeId() == 8L).findFirst().orElseThrow();
            assertThat(amountOf(octB, "DA")).isEqualByComparingTo("10000"); // old 50% still applies to October
            inTx(() -> {
                service.delete(october.getId(), "Duplicate bill generated", "tester");
                return null;
            });
        } finally {
            when(employees.findAllMahait()).thenReturn(normalTwo);
            restubAttendance(Map.of());
            inTx(() -> {
                added.forEach(s -> {
                    s.setActive(false);
                    salaryRepository.save(s);
                });
                return null;
            });
        }
    }
}
