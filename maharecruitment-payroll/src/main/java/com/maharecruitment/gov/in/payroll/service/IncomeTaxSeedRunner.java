package com.maharecruitment.gov.in.payroll.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollSetting;
import com.maharecruitment.gov.in.payroll.repository.IncomeTaxYearRepository;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollSettingRepository;

/**
 * First start with income tax: loads the FY 2026-27 rules from a SQL file when they are missing, and adds the TDS
 * deduction component and its three settings. Nothing is overwritten once it exists.
 *
 * <p>TDS_AUTO_DEDUCT starts as N so that no pay changes until payroll switches it on deliberately.
 */
@Component
@Order(210)
public class IncomeTaxSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IncomeTaxSeedRunner.class);
    private static final String SEED_FINANCIAL_YEAR = "2026-27";

    private final JdbcTemplate jdbcTemplate;
    private final PlatformTransactionManager transactionManager;
    private final IncomeTaxYearRepository yearRepository;
    private final PayComponentRepository componentRepository;
    private final PayrollSettingRepository settingRepository;

    public IncomeTaxSeedRunner(JdbcTemplate jdbcTemplate, PlatformTransactionManager transactionManager,
            IncomeTaxYearRepository yearRepository, PayComponentRepository componentRepository,
            PayrollSettingRepository settingRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.transactionManager = transactionManager;
        this.yearRepository = yearRepository;
        this.componentRepository = componentRepository;
        this.settingRepository = settingRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> seed());
        } catch (RuntimeException ex) {
            // a failure here must not stop the application; the screens work without the seed
            log.warn("Could not load the income tax defaults: {}", ex.getMessage());
        }
    }

    void seed() {
        if (!yearRepository.existsByFinancialYearAndRegime(SEED_FINANCIAL_YEAR, IncomeTaxService.NEW_REGIME)) {
            jdbcTemplate.execute((java.sql.Connection connection) -> {
                ScriptUtils.executeSqlScript(connection, new ClassPathResource("payroll/income-tax-seed-2026-27.sql"));
                return null;
            });
            log.info("Loaded the income tax rules of FY {} (new regime)", SEED_FINANCIAL_YEAR);
        }
        if (componentRepository.findAll().stream()
                .noneMatch(c -> IncomeTaxService.DEFAULT_COMPONENT.equalsIgnoreCase(c.getCode()))) {
            PayComponent tds = new PayComponent();
            tds.setCode(IncomeTaxService.DEFAULT_COMPONENT);
            tds.setName("Income Tax (TDS)");
            tds.setType(ComponentType.DEDUCTION);
            tds.setDisplayOrder(90);
            tds.setShowOnPayslip(true);
            tds.setCreatedBy("SYSTEM");
            componentRepository.save(tds);
            log.info("Added the TDS deduction component");
        }
        addSetting(IncomeTaxService.SETTING_AUTO_DEDUCT, "N", "Y,N",
                "Y: payroll bills deduct monthly income tax (TDS) from the Income Tax module. N: no TDS is calculated.");
        addSetting(IncomeTaxService.SETTING_COMPONENT, IncomeTaxService.DEFAULT_COMPONENT, null,
                "Code of the deduction component that carries TDS on the payslip.");
        addSetting(IncomeTaxService.SETTING_EXEMPT, "NONE", null,
                "Comma separated codes of earning components that are not taxable (for example a reimbursement). NONE for none.");
        // Form 16 deductor details: the name and address are known, the numbers must be entered by payroll
        addSetting(Form16Service.SETTING_NAME, "Maharashtra Information Technology Corporation Limited", null,
                "Form 16: name of the deductor (employer).");
        addSetting(Form16Service.SETTING_ADDRESS,
                "Apeejay House, 3rd Floor, Dinshaw Vachha Road, Near KC College, Churchgate, Mumbai 400020", null,
                "Form 16: address of the deductor.");
        addSetting(Form16Service.SETTING_TAN, Form16Service.NOT_SET, null, "Form 16: TAN of the deductor.");
        addSetting(Form16Service.SETTING_PAN, Form16Service.NOT_SET, null, "Form 16: PAN of the deductor.");
        addSetting(Form16Service.SETTING_SIGNATORY, Form16Service.NOT_SET, null,
                "Form 16: name of the person responsible for deduction, who signs the certificate.");
        addSetting(Form16Service.SETTING_SIGNATORY_DESIGNATION, Form16Service.NOT_SET, null,
                "Form 16: designation of the person who signs the certificate.");
    }

    private void addSetting(String key, String value, String allowed, String description) {
        if (settingRepository.existsById(key)) {
            return;
        }
        PayrollSetting setting = new PayrollSetting();
        setting.setKey(key);
        setting.setValue(value);
        setting.setAllowedValues(allowed);
        setting.setDescription(description);
        setting.setCreatedBy("SYSTEM");
        settingRepository.save(setting);
    }
}
