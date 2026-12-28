package com.maharecruitment.gov.in.payroll.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import com.maharecruitment.gov.in.payroll.engine.IncomeTaxEngine;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.EmployeeComponent;
import com.maharecruitment.gov.in.payroll.entity.EmployeeSalary;
import com.maharecruitment.gov.in.payroll.entity.EmployeeTaxCalculation;
import com.maharecruitment.gov.in.payroll.entity.LeaveBalance;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRun;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollRunEmployee;
import com.maharecruitment.gov.in.payroll.repository.EmployeeComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeSalaryRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeTaxCalculationRepository;
import com.maharecruitment.gov.in.payroll.repository.EmployeeTaxDeclarationRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxHistoryRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxSlabRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxSurchargeRepository;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxYearRepository;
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
import com.maharecruitment.gov.in.payroll.service.PayrollAttendanceService.MonthAttendance;
import com.maharecruitment.gov.in.recruitment.entity.EmployeeEntity;

/**
 * The income tax module inside real bills: the seed file, the TDS line of a generated bill, the month-to-month
 * adjustment, the declaration and the guarantee that an approved bill is left alone. Real repositories on H2; only
 * attendance and the employee list are fakes.
 */
class IncomeTaxPayrollIntegrationTest {

    private LocalContainerEntityManagerFactoryBean factory;
    private TransactionTemplate tx;
    private java.sql.Connection keepAlive;

    private PayrollRunService service;
    private IncomeTaxService taxService;
    private PayrollRunEmployeeRepository runEmployeeRepository;
    private PayrollSettingRepository settingRepository;
    private EmployeeTaxCalculationRepository calculationRepository;
    private EmployeeTaxDeclarationRepository declarationRepository;
    private IncomeTaxYearRepository yearRepository;
    private IncomeTaxSlabRepository slabRepository;
    private IncomeTaxSurchargeRepository surchargeRepository;
    private TaxDeclarationService declarationService;
    private IncomeTaxSeedRunner seedRunner;

    /** The structure pays 48,060 a month; the special allowance lifts it to 1,48,060 (48,060 + 1,00,000). */
    private static final BigDecimal MONTHLY_GROSS = new BigDecimal("148060");

    @BeforeEach
    void setUp() throws java.sql.SQLException {
        var dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:tax_" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=0", "sa", "");
        keepAlive = dataSource.getConnection();
        factory = new LocalContainerEntityManagerFactoryBean();
        factory.setDataSource(dataSource);
        factory.setPackagesToScan("com.maharecruitment.gov.in.payroll.entity");
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.getJpaPropertyMap().put("hibernate.hbm2ddl.auto", "create");
        factory.afterPropertiesSet();

        var entityManager = SharedEntityManagerCreator.createSharedEntityManager(factory.getObject());
        var repositories = new JpaRepositoryFactory(entityManager);
        var transactionManager = new JpaTransactionManager(factory.getObject());
        tx = new TransactionTemplate(transactionManager);

        PayrollRunRepository runRepository = repositories.getRepository(PayrollRunRepository.class);
        runEmployeeRepository = repositories.getRepository(PayrollRunEmployeeRepository.class);
        LeaveBalanceRepository leaveBalanceRepository = repositories.getRepository(LeaveBalanceRepository.class);
        EmployeeSalaryRepository salaryRepository = repositories.getRepository(EmployeeSalaryRepository.class);
        SalaryStructureRepository structureRepository = repositories.getRepository(SalaryStructureRepository.class);
        settingRepository = repositories.getRepository(PayrollSettingRepository.class);
        PayComponentRepository componentRepository = repositories.getRepository(PayComponentRepository.class);
        StructureRuleRepository ruleRepository = repositories.getRepository(StructureRuleRepository.class);
        PayrollSlabRepository payrollSlabRepository = repositories.getRepository(PayrollSlabRepository.class);
        PayrollLeaveTypeRepository leaveTypeRepository = repositories.getRepository(PayrollLeaveTypeRepository.class);
        LeavePolicyRepository policyRepository = repositories.getRepository(LeavePolicyRepository.class);
        RolePermissionRepository permissionRepository = repositories.getRepository(RolePermissionRepository.class);
        EmployeeComponentRepository employeeComponentRepository = repositories.getRepository(EmployeeComponentRepository.class);
        yearRepository = repositories.getRepository(IncomeTaxYearRepository.class);
        slabRepository = repositories.getRepository(IncomeTaxSlabRepository.class);
        surchargeRepository = repositories.getRepository(IncomeTaxSurchargeRepository.class);
        declarationRepository = repositories.getRepository(EmployeeTaxDeclarationRepository.class);
        calculationRepository = repositories.getRepository(EmployeeTaxCalculationRepository.class);

        PayrollTestData testData = new PayrollTestData(componentRepository, structureRepository, ruleRepository,
                leaveTypeRepository, settingRepository, permissionRepository);
        tx.executeWithoutResult(status -> testData.insert());

        // the production seed: FY 2026-27 rules from the SQL file, the TDS component and the settings
        seedRunner = new IncomeTaxSeedRunner(new JdbcTemplate(dataSource), transactionManager, yearRepository,
                componentRepository, settingRepository);
        seedRunner.run(null);

        PayrollEmployeeRepository employees = mock(PayrollEmployeeRepository.class);
        when(employees.findAllMahait()).thenReturn(List.of(employee()));
        PayrollAttendanceService attendance = mock(PayrollAttendanceService.class);
        MonthAttendance full = new MonthAttendance();
        full.present = 20;
        full.weekOff = 6;
        full.holiday = 4;
        when(attendance.loadMonth(anyInt(), anyInt(), any())).thenReturn(Map.of(1L, full));

        var billGroupRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.BillGroupRepository.class);
        var billMemberRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.BillGroupMemberRepository.class);
        var arrearsRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.ArrearsEntryRepository.class);
        var deletionRepository = repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.PayrollBillDeletionRepository.class);
        BillGroupService billGroupService = new BillGroupService(billGroupRepository, billMemberRepository,
                repositories.getRepository(com.maharecruitment.gov.in.payroll.repository.BillGroupAuditRepository.class), employees);
        ArrearsService arrearsService = new ArrearsService(arrearsRepository, componentRepository, runEmployeeRepository);
        PayrollSettingService settings = new PayrollSettingService(settingRepository);
        service = new PayrollRunService(runRepository, runEmployeeRepository, employees, salaryRepository,
                employeeComponentRepository, ruleRepository, payrollSlabRepository, leaveTypeRepository, policyRepository,
                leaveBalanceRepository, attendance, settings, billGroupService, arrearsService, componentRepository,
                deletionRepository);
        taxService = new IncomeTaxService(yearRepository, slabRepository, surchargeRepository, declarationRepository,
                calculationRepository, repositories.getRepository(IncomeTaxHistoryRepository.class), settings,
                componentRepository);
        service.setIncomeTaxService(taxService);
        arrearsService.setIncomeTaxService(taxService);
        declarationService = new TaxDeclarationService(declarationRepository, yearRepository);

        tx.executeWithoutResult(status -> {
            var structure = structureRepository.findByNameIgnoreCase("MAHAIT Standard").orElseThrow();
            EmployeeSalary salary = new EmployeeSalary();
            salary.setEmployeeId(1L);
            salary.setStructure(structure);
            salary.setInputAmount(new BigDecimal("24407"));
            salary.setCtcAmount(new BigDecimal("51060"));
            salary.setEffectiveFrom(LocalDate.of(2026, 1, 1));
            salary.getOverrides().put("HI", new BigDecimal("424"));
            salaryRepository.save(salary);

            PayComponent special = new PayComponent();
            special.setCode("SPECIAL");
            special.setName("Special Allowance");
            special.setType(ComponentType.EARNING);
            special.setDisplayOrder(50);
            special = componentRepository.save(special);
            EmployeeComponent extra = new EmployeeComponent();
            extra.setEmployeeId(1L);
            extra.setComponent(special);
            extra.setAmount(new BigDecimal("100000"));
            extra.setProrate(false);
            extra.setEffectiveFrom(LocalDate.of(2026, 1, 1));
            employeeComponentRepository.save(extra);

            LeaveBalance balance = new LeaveBalance();
            balance.setEmployeeId(1L);
            balance.setLeaveTypeCode("EL");
            balance.setYear(2026);
            balance.setMonth(3);
            balance.setOpening(new BigDecimal("99"));
            balance.setClosing(new BigDecimal("99"));
            balance.setSource("MANUAL");
            leaveBalanceRepository.save(balance);
        });
    }

    @AfterEach
    void tearDown() throws java.sql.SQLException {
        try (var connection = keepAlive) {
            factory.destroy();
        }
    }

    private static EmployeeEntity employee() {
        EmployeeEntity employee = new EmployeeEntity();
        employee.setEmployeeId(1L);
        employee.setEmployeeCode("MH001");
        employee.setFullName("Asha A");
        employee.setRecruitmentType("MAHAIT");
        employee.setStatus("ACTIVE");
        employee.setJoiningDate(LocalDate.of(2025, 1, 1));
        return employee;
    }

    private <T> T inTx(Supplier<T> work) {
        return tx.execute(status -> work.get());
    }

    private void switchTds(String value) {
        inTx(() -> {
            var setting = settingRepository.findById(IncomeTaxService.SETTING_AUTO_DEDUCT).orElseThrow();
            setting.setValue(value);
            return settingRepository.save(setting);
        });
    }

    private PayrollRunEmployee generate(int month) {
        PayrollRun run = inTx(() -> service.generate(2026, month, "tester"));
        return inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId())).get(0);
    }

    private static BigDecimal tdsOf(PayrollRunEmployee line) {
        return line.getComponents().stream().filter(c -> c.getCode().equals("TDS")).map(PayrollRunComponent::getEarnedAmount)
                .findFirst().orElse(BigDecimal.ZERO);
    }

    private BigDecimal annualTaxOf(BigDecimal salary) {
        var rules = inTx(() -> taxService.rules("2026-27", "NEW")).orElseThrow();
        return IncomeTaxEngine.calculate(rules, new IncomeTaxEngine.Income(salary, null, null, null, true)).totalTax();
    }

    // ------------------------------------------------------------------ seed

    @Test
    void theSeedFileLoadsTheRulesTheTdsComponentAndSwitchedOffSetting() {
        var rules = inTx(() -> taxService.rules("2026-27", "NEW")).orElseThrow();
        assertThat(rules.standardDeduction()).isEqualByComparingTo("75000");
        assertThat(rules.rebateLimit()).isEqualByComparingTo("1200000");
        assertThat(rules.maxRebate()).isEqualByComparingTo("60000");
        assertThat(rules.cessPercent()).isEqualByComparingTo("4");
        assertThat(rules.slabs()).hasSize(7);
        assertThat(rules.slabs().get(6).max()).isNull();
        assertThat(rules.surcharges()).extracting(IncomeTaxEngine.SurchargeRule::percent)
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(new BigDecimal("10"), new BigDecimal("15"), new BigDecimal("25"));
        assertThat(inTx(() -> settingRepository.findById(IncomeTaxService.SETTING_AUTO_DEDUCT).orElseThrow().getValue()))
                .isEqualTo("N");
        assertThat(inTx(() -> taxService.autoDeductEnabled())).isFalse();
    }

    @Test
    void seedingAgainChangesNothing() {
        long before = inTx(() -> slabRepository.count());
        inTx(() -> {
            var year = yearRepository.findAll().get(0);
            year.setStandardDeduction(new BigDecimal("80000"));
            return yearRepository.save(year);
        });
        seedRunner.run(null); // a second start must not overwrite what payroll edited
        assertThat(inTx(() -> slabRepository.count())).isEqualTo(before);
        assertThat(inTx(() -> yearRepository.count())).isEqualTo(1);
        assertThat(inTx(() -> yearRepository.findAll().get(0).getStandardDeduction())).isEqualByComparingTo("80000");
    }

    // ------------------------------------------------------------------ a bill

    @Test
    void noTdsIsDeductedWhileTheSettingIsOff() {
        PayrollRunEmployee line = generate(4);
        assertThat(tdsOf(line)).isEqualByComparingTo("0");
        assertThat(line.getComponents()).extracting(PayrollRunComponent::getCode).doesNotContain("TDS");
        assertThat(inTx(() -> calculationRepository.count())).isZero();
    }

    @Test
    void aBillDeductsOneTwelfthOfTheAnnualTaxAndRecordsTheCalculation() {
        switchTds("Y");
        PayrollRunEmployee line = generate(4);

        assertThat(line.getGrossEarned()).isEqualByComparingTo(MONTHLY_GROSS);
        BigDecimal annual = annualTaxOf(MONTHLY_GROSS.multiply(BigDecimal.valueOf(12)));
        BigDecimal expected = annual.divide(BigDecimal.valueOf(12), 0, RoundingMode.HALF_UP);
        assertThat(annual.signum()).isPositive();
        assertThat(tdsOf(line)).isEqualByComparingTo(expected);
        assertThat(line.getComponents().stream().filter(c -> c.getCode().equals("TDS")).count()).isEqualTo(1);
        assertThat(line.getTotalDeduction()).isEqualByComparingTo(new BigDecimal("3624").add(expected));
        assertThat(line.getNetPayable()).isEqualByComparingTo(line.getGrossEarned().subtract(line.getTotalDeduction()));

        List<EmployeeTaxCalculation> history = inTx(() -> taxService.history(1L, "2026-27"));
        assertThat(history).hasSize(1);
        EmployeeTaxCalculation row = history.get(0);
        assertThat(row.getSource()).isEqualTo("RUN");
        assertThat(row.getTotalAnnualTax()).isEqualByComparingTo(annual);
        assertThat(row.getMonthlyTds()).isEqualByComparingTo(expected);
        assertThat(row.getRemainingMonths()).isEqualTo(12);
        assertThat(row.getTaxAlreadyDeducted()).isEqualByComparingTo("0");
        assertThat(row.getSlabDetail()).isNotBlank();
    }

    @Test
    void regeneratingADraftNeitherDuplicatesTheTdsNorItsHistory() {
        switchTds("Y");
        generate(4);
        PayrollRun run = inTx(() -> service.generate(2026, 4, null, "tester", true));
        PayrollRunEmployee line = inTx(() -> runEmployeeRepository.findDetailedByRunId(run.getId())).get(0);
        assertThat(line.getComponents().stream().filter(c -> c.getCode().equals("TDS")).count()).isEqualTo(1);
        assertThat(inTx(() -> calculationRepository.count())).isEqualTo(1);
    }

    @Test
    void theNextMonthCreditsTheTdsAlreadyDeductedSoTheYearClosesOnTheAnnualTax() {
        switchTds("Y");
        BigDecimal april = tdsOf(generate(4));
        PayrollRunEmployee mayLine = generate(5);
        BigDecimal may = tdsOf(mayLine);

        List<EmployeeTaxCalculation> history = inTx(() -> taxService.history(1L, "2026-27"));
        EmployeeTaxCalculation latest = history.get(0);
        assertThat(latest.getCalcMonth()).isEqualTo(5);
        // May sees April's TDS and 11 months left
        assertThat(latest.getTaxAlreadyDeducted()).isEqualByComparingTo(april);
        assertThat(latest.getRemainingMonths()).isEqualTo(11);
        assertThat(april.add(may)).isLessThanOrEqualTo(latest.getTotalAnnualTax());
        assertThat(may).isEqualByComparingTo(
                latest.getTotalAnnualTax().subtract(april).divide(BigDecimal.valueOf(11), 0, RoundingMode.HALF_UP));
        // both bills stay in the history, nothing was rewritten
        assertThat(history).hasSize(2);
    }

    @Test
    void anApprovedBillIsNeverRecalculated() {
        switchTds("Y");
        PayrollRun april = inTx(() -> service.generate(2026, 4, "tester"));
        BigDecimal before = tdsOf(inTx(() -> runEmployeeRepository.findDetailedByRunId(april.getId())).get(0));
        inTx(() -> service.verify(april.getId(), "tester"));
        inTx(() -> service.approve(april.getId(), "tester"));

        // a declaration that would change the tax, then the same bill again
        inTx(() -> declarationService.save(1L, "2026-27", "NEW", true, new BigDecimal("2000000"), new BigDecimal("100000"),
                BigDecimal.ZERO, BigDecimal.ZERO, null, true, "tester"));
        assertThatThrownBy(() -> inTx(() -> service.generate(2026, 4, null, "tester", true)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("APPROVED");
        assertThat(tdsOf(inTx(() -> runEmployeeRepository.findDetailedByRunId(april.getId())).get(0)))
                .isEqualByComparingTo(before);
    }

    // ------------------------------------------------------------------ declaration

    @Test
    void aSubmittedDeclarationCreditsThePreviousEmployerSalaryAndTds() {
        switchTds("Y");
        inTx(() -> declarationService.save(1L, "2026-27", "NEW", true, new BigDecimal("600000"), new BigDecimal("20000"),
                BigDecimal.ZERO, BigDecimal.ZERO, "joined from another employer", true, "tester"));
        generate(4);
        EmployeeTaxCalculation row = inTx(() -> taxService.history(1L, "2026-27")).get(0);
        assertThat(row.getPreviousEmployerTds()).isEqualByComparingTo("20000");
        assertThat(row.getTaxAlreadyDeducted()).isEqualByComparingTo("20000");
        BigDecimal annual = annualTaxOf(MONTHLY_GROSS.multiply(BigDecimal.valueOf(12)).add(new BigDecimal("600000")));
        assertThat(row.getTotalAnnualTax()).isEqualByComparingTo(annual);
        assertThat(row.getRemainingTax()).isEqualByComparingTo(annual.subtract(new BigDecimal("20000")));
    }

    @Test
    void aDraftDeclarationIsIgnored() {
        switchTds("Y");
        inTx(() -> declarationService.save(1L, "2026-27", "NEW", true, new BigDecimal("600000"), new BigDecimal("20000"),
                BigDecimal.ZERO, BigDecimal.ZERO, null, false, "tester"));
        generate(4);
        EmployeeTaxCalculation row = inTx(() -> taxService.history(1L, "2026-27")).get(0);
        assertThat(row.getPreviousEmployerTds()).isEqualByComparingTo("0");
        assertThat(row.getTotalAnnualTax()).isEqualByComparingTo(
                annualTaxOf(MONTHLY_GROSS.multiply(BigDecimal.valueOf(12))));
    }

    @Test
    void aRegimeThatIsNotSetUpCannotBeChosen() {
        assertThatThrownBy(() -> inTx(() -> declarationService.save(1L, "2026-27", "OLD", true, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null, true, "tester")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("OLD regime is not set up");
    }

    @Test
    void anExemptComponentIsLeftOutOfTaxablePay() {
        switchTds("Y");
        inTx(() -> {
            var setting = settingRepository.findById(IncomeTaxService.SETTING_EXEMPT).orElseThrow();
            setting.setValue("SPECIAL");
            return settingRepository.save(setting);
        });
        PayrollRunEmployee line = generate(4);
        // 48,060 a month x 12 is far below the rebate limit: no tax although 1,48,060 is paid
        assertThat(line.getGrossEarned()).isEqualByComparingTo(MONTHLY_GROSS);
        assertThat(tdsOf(line)).isEqualByComparingTo("0");
    }

    @Test
    void aFinancialYearWithoutRulesDeductsNothing() {
        switchTds("Y");
        inTx(() -> {
            var year = yearRepository.findAll().get(0);
            year.setActive(false);
            return yearRepository.save(year);
        });
        PayrollRunEmployee line = generate(4);
        assertThat(tdsOf(line)).isEqualByComparingTo("0");
        assertThat(inTx(() -> calculationRepository.count())).isZero();
    }

    @Test
    void financialYearsRunAprilToMarch() {
        assertThat(IncomeTaxService.financialYearOf(java.time.YearMonth.of(2026, 4))).isEqualTo("2026-27");
        assertThat(IncomeTaxService.financialYearOf(java.time.YearMonth.of(2027, 3))).isEqualTo("2026-27");
        assertThat(IncomeTaxService.financialYearOf(java.time.YearMonth.of(2027, 4))).isEqualTo("2027-28");
        assertThat(IncomeTaxService.financialYearOf(java.time.YearMonth.of(2099, 12))).isEqualTo("2099-00");
        assertThatThrownBy(() -> IncomeTaxService.requireFinancialYear("2026-28")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void monthsToComeStopAtTheMonthOfLeavingAndSkipMonthsAlreadyBilled() {
        var april = java.time.YearMonth.of(2026, 4);
        assertThat(IncomeTaxService.monthsToCome(april, "2026-27", java.util.Set.of(), null)).isEqualTo(11);
        assertThat(IncomeTaxService.monthsToCome(april, "2026-27", java.util.Set.of(), LocalDate.of(2026, 9, 15))).isEqualTo(5);
        assertThat(IncomeTaxService.monthsToCome(april, "2026-27",
                java.util.Set.of(java.time.YearMonth.of(2026, 5), java.time.YearMonth.of(2026, 6)), null)).isEqualTo(9);
        assertThat(IncomeTaxService.monthsToCome(java.time.YearMonth.of(2027, 3), "2026-27", java.util.Set.of(), null)).isZero();
    }
}
