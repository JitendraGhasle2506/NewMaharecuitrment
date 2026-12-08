package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.maharecruitment.gov.in.payroll.entity.CalcMethod;
import com.maharecruitment.gov.in.payroll.entity.ComponentType;
import com.maharecruitment.gov.in.payroll.entity.PayComponent;
import com.maharecruitment.gov.in.payroll.entity.PayrollLeaveType;
import com.maharecruitment.gov.in.payroll.entity.PayrollSetting;
import com.maharecruitment.gov.in.payroll.entity.RolePermission;
import com.maharecruitment.gov.in.payroll.entity.SalaryStructure;
import com.maharecruitment.gov.in.payroll.entity.StructureRule;
import com.maharecruitment.gov.in.payroll.repository.PayComponentRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollLeaveTypeRepository;
import com.maharecruitment.gov.in.payroll.repository.PayrollSettingRepository;
import com.maharecruitment.gov.in.payroll.repository.RolePermissionRepository;
import com.maharecruitment.gov.in.payroll.repository.SalaryStructureRepository;
import com.maharecruitment.gov.in.payroll.repository.StructureRuleRepository;

/**
 * Starting data so the screens are usable on day one. It runs only for a table that is still empty, so it never
 * overwrites what administrators maintain. Everything seeded here can be edited or deactivated on screen.
 * The default structure reproduces the MAHAIT salary sheet (Basic, DA 60%, HRA 30%, balancing Other Allowance,
 * employer PF 12% of Basic+DA capped at 3000, Professional Tax 200, Health Insurance entered per employee).
 */
@Component
@Order(200)
public class PayrollSeedService implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PayrollSeedService.class);

    private final PayComponentRepository componentRepository;
    private final SalaryStructureRepository structureRepository;
    private final StructureRuleRepository ruleRepository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;
    private final PayrollSettingRepository settingRepository;
    private final RolePermissionRepository permissionRepository;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public PayrollSeedService(
            PayComponentRepository componentRepository,
            SalaryStructureRepository structureRepository,
            StructureRuleRepository ruleRepository,
            PayrollLeaveTypeRepository leaveTypeRepository,
            PayrollSettingRepository settingRepository,
            RolePermissionRepository permissionRepository,
            JdbcTemplate jdbcTemplate,
            TransactionTemplate transactionTemplate) {
        this.componentRepository = componentRepository;
        this.structureRepository = structureRepository;
        this.ruleRepository = ruleRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.settingRepository = settingRepository;
        this.permissionRepository = permissionRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            dropOneRunPerMonthConstraint();
        } catch (RuntimeException ex) {
            log.warn("Could not drop the old one-run-per-month constraint of payroll_run: {}", ex.getMessage());
        }
        try {
            // Hibernate once generated a CHECK on status listing the old values only; CANCELLED would be refused
            jdbcTemplate.execute("alter table payroll_run drop constraint if exists payroll_run_status_check");
        } catch (RuntimeException ex) {
            log.warn("Could not drop the old status check of payroll_run: {}", ex.getMessage());
        }
        try {
            transactionTemplate.executeWithoutResult(status -> {
                seedSettings();
                seedStructure();
                seedLeaveTypes();
                seedPermissions();
            });
        } catch (RuntimeException ex) {
            log.warn("Payroll seed data was not created: {}", ex.getMessage(), ex);
        }
        try {
            seedMenus();
        } catch (RuntimeException ex) {
            log.warn("Payroll menu entries were not created: {}", ex.getMessage());
        }
    }

    /**
     * Earlier versions allowed one payroll run per month through a unique constraint. Regular, supplementary and
     * arrears bills of the same month now live side by side, so that constraint is removed when found.
     */
    private void dropOneRunPerMonthConstraint() {
        java.util.Set<String> names = new java.util.HashSet<>();
        jdbcTemplate.execute((java.sql.Connection connection) -> {
            java.util.Map<String, java.util.Set<String>> columnsByIndex = new java.util.HashMap<>();
            for (String table : List.of("payroll_run", "PAYROLL_RUN")) {
                try (java.sql.ResultSet rs = connection.getMetaData().getIndexInfo(null, null, table, true, false)) {
                    while (rs.next()) {
                        String name = rs.getString("INDEX_NAME");
                        String column = rs.getString("COLUMN_NAME");
                        if (name != null && column != null) {
                            columnsByIndex.computeIfAbsent(name, k -> new java.util.HashSet<>()).add(column.toLowerCase());
                        }
                    }
                }
            }
            columnsByIndex.forEach((name, columns) -> {
                if (columns.equals(java.util.Set.of("year_val", "month_val"))) {
                    names.add(name);
                }
            });
            return null;
        });
        for (String name : names) {
            String quoted = "\"" + name.replace("\"", "") + "\"";
            try {
                jdbcTemplate.execute("alter table payroll_run drop constraint if exists " + quoted);
            } catch (RuntimeException ignored) {
                // not a constraint: it may be a plain unique index
            }
            try {
                jdbcTemplate.execute("drop index if exists " + quoted);
            } catch (RuntimeException ignored) {
                // already gone with the constraint
            }
            log.info("Dropped the one-run-per-month unique index {} of payroll_run", name);
        }
    }

    private void seedSettings() {
        if (settingRepository.count() > 0) {
            return;
        }
        setting(PayrollSettingService.DAYS_BASIS, "CALENDAR", "Divisor for paid-days proration: CALENDAR uses the days of the month, FIXED_30 always 30.", "CALENDAR,FIXED_30");
        setting(PayrollSettingService.AMOUNT_DECIMALS, "0", "Decimal places of every calculated amount (0 = whole rupees).", "0,2");
        setting(PayrollSettingService.AUTO_ADJUST_ABSENT, "N", "Y: absent days are covered from leave balances (by priority) before they become LOP.", "Y,N");
        setting(PayrollSettingService.LEAVE_FALLBACK, "N", "Y: when the applied leave type has no balance, use another type by priority instead of LOP.", "Y,N");
        setting(PayrollSettingService.REQUIRE_MONTH_END, "Y", "Y: payroll can be generated only after the month has ended.", "Y,N");
    }

    private void setting(String key, String value, String description, String allowed) {
        PayrollSetting setting = new PayrollSetting();
        setting.setKey(key);
        setting.setValue(value);
        setting.setDescription(description);
        setting.setAllowedValues(allowed);
        setting.setCreatedBy("SYSTEM");
        settingRepository.save(setting);
    }

    private void seedStructure() {
        if (componentRepository.count() > 0 || structureRepository.count() > 0) {
            return;
        }
        PayComponent basic = component("BASIC", "Basic Scale (as per policy)", ComponentType.EARNING, 10, true);
        PayComponent da = component("DA", "Dearness Allowance", ComponentType.EARNING, 20, true);
        PayComponent hra = component("HRA", "House Rent Allowance", ComponentType.EARNING, 30, true);
        PayComponent other = component("OTHER", "Other Allowance (CTC Difference)", ComponentType.EARNING, 40, true);
        PayComponent pfEmployer = component("PF_ER", "Provident Fund Employer", ComponentType.EMPLOYER_CONTRIBUTION, 50, false);
        PayComponent pfEmployee = component("PF_EE", "Provident Fund Employee", ComponentType.DEDUCTION, 60, true);
        PayComponent pt = component("PT", "Professional Tax", ComponentType.DEDUCTION, 70, true);
        PayComponent health = component("HI", "Health Insurance", ComponentType.DEDUCTION, 80, true);

        SalaryStructure structure = new SalaryStructure();
        structure.setName("MAHAIT Standard");
        structure.setDescription("Default structure from the MAHAIT salary sheet. Edit or replace on screen.");
        structure.setCreatedBy("SYSTEM");
        structure = structureRepository.save(structure);

        rule(structure, basic, CalcMethod.FORMULA, null, null, "INPUT", 10, true);
        rule(structure, da, CalcMethod.PERCENT_OF_COMPONENTS, "60", "BASIC", null, 20, true);
        rule(structure, hra, CalcMethod.PERCENT_OF_COMPONENTS, "30", "BASIC", null, 30, true);
        rule(structure, pfEmployer, CalcMethod.FORMULA, null, null, "MIN(0.12*(BASIC+DA),3000)", 40, false);
        rule(structure, other, CalcMethod.BALANCING, null, null, null, 50, true);
        rule(structure, pfEmployee, CalcMethod.FORMULA, null, null, "PF_ER", 60, false);
        rule(structure, pt, CalcMethod.FIXED, "200", null, null, 70, false);
        rule(structure, health, CalcMethod.INPUT_MONTHLY, "0", null, null, 80, false);
    }

    private PayComponent component(String code, String name, ComponentType type, int order, boolean show) {
        PayComponent component = new PayComponent();
        component.setCode(code);
        component.setName(name);
        component.setType(type);
        component.setDisplayOrder(order);
        component.setShowOnPayslip(show);
        component.setCreatedBy("SYSTEM");
        return componentRepository.save(component);
    }

    private void rule(SalaryStructure structure, PayComponent component, CalcMethod method, String value,
            String bases, String formula, int sequence, boolean prorate) {
        StructureRule rule = new StructureRule();
        rule.setStructure(structure);
        rule.setComponent(component);
        rule.setMethod(method);
        rule.setValue(value == null ? null : new BigDecimal(value));
        rule.setBaseCodes(bases);
        rule.setFormula(formula);
        rule.setSequence(sequence);
        rule.setProrate(prorate);
        rule.setCreatedBy("SYSTEM");
        ruleRepository.save(rule);
    }

    private void seedLeaveTypes() {
        if (leaveTypeRepository.count() > 0) {
            return;
        }
        leaveType("EL", "Earned Leave", "EL,Earned Leave,Privilege Leave,PL", true, true, 30);
        leaveType("CL", "Casual Leave", "CL,Casual Leave", true, true, 10);
        leaveType("SL", "Sick Leave", "SL,Sick Leave", true, true, 20);
    }

    private void leaveType(String code, String name, String aliases, boolean paid, boolean deducts, int priority) {
        PayrollLeaveType type = new PayrollLeaveType();
        type.setCode(code);
        type.setName(name);
        type.setAliases(aliases);
        type.setPaid(paid);
        type.setDeductsBalance(deducts);
        type.setPriority(priority);
        type.setCreatedBy("SYSTEM");
        leaveTypeRepository.save(type);
    }

    private void seedPermissions() {
        if (permissionRepository.count() > 0) {
            // permissions added by later versions: give them to HR once, when no role holds them yet
            for (PayrollPermission added : List.of(PayrollPermission.BILL_GROUP_MANAGE, PayrollPermission.ARREARS_MANAGE,
                    PayrollPermission.BILL_DELETE, PayrollPermission.STATEMENT_VIEW)) {
                boolean held = permissionRepository.findAll().stream().anyMatch(p -> added.name().equals(p.getPermission()));
                if (!held) {
                    grant("ROLE_HR", added);
                }
            }
            return;
        }
        grant("ROLE_HR", PayrollPermission.MASTER_VIEW, PayrollPermission.MASTER_MANAGE, PayrollPermission.SALARY_ASSIGN,
                PayrollPermission.LEAVE_BALANCE_MANAGE, PayrollPermission.RUN_CREATE, PayrollPermission.RUN_VERIFY,
                PayrollPermission.PAYSLIP_VIEW_ALL, PayrollPermission.REPORT_EXPORT, PayrollPermission.BILL_GROUP_MANAGE,
                PayrollPermission.ARREARS_MANAGE, PayrollPermission.BILL_DELETE, PayrollPermission.STATEMENT_VIEW);
        grant("ROLE_EMPLOYEE", PayrollPermission.PAYSLIP_VIEW_SELF);
    }

    private void grant(String role, PayrollPermission... permissions) {
        for (PayrollPermission permission : permissions) {
            RolePermission granted = new RolePermission();
            granted.setRoleName(role);
            granted.setPermission(permission.name());
            permissionRepository.save(granted);
        }
    }

    /** Sidebar entries live in mst_menu / menu_role like every other screen. Skipped quietly if the tables differ. */
    private void seedMenus() {
        // earlier versions named this entry just "Payroll"
        jdbcTemplate.update("update mst_menu set menu_name_english = ?, menu_name_marathi = ? "
                + "where upper(url) = '/PAYROLL' and menu_name_english = 'Payroll'",
                "MahaIT Payroll Management", "MahaIT Payroll Management");
        menu("MahaIT Payroll Management", "fa-solid fa-indian-rupee-sign", "/payroll", List.of("ROLE_ADMIN", "ROLE_MAHAIT_ADMIN", "ROLE_HR"));
        menu("My Payslips", "fa-solid fa-file-invoice-dollar", "/payroll/my-payslips", List.of("ROLE_EMPLOYEE"));

        // the payroll entry becomes a parent menu (is_sub_menu = 0) holding the screens as submenus
        jdbcTemplate.update("update mst_menu set is_sub_menu = 0 where upper(url) = '/PAYROLL'");
        List<String> roles = List.of("ROLE_ADMIN", "ROLE_MAHAIT_ADMIN", "ROLE_HR");
        // The sidebar lists submenus by id, so Dashboard must hold the lowest id. A database seeded before the
        // dashboard existed has it last: drop the payroll submenus once so they are re-created in the right order.
        Integer misplaced = jdbcTemplate.queryForObject("""
                select count(*) from sub_menu_mst o
                join mst_menu m on m.menu_id = o.menu_id and upper(m.url) = '/PAYROLL'
                where upper(o.url) <> '/PAYROLL/DASHBOARD'
                  and (not exists (select 1 from sub_menu_mst d where upper(d.url) = '/PAYROLL/DASHBOARD')
                       or o.sub_menu_id < (select min(d.sub_menu_id) from sub_menu_mst d
                                           where upper(d.url) = '/PAYROLL/DASHBOARD'))
                """, Integer.class);
        if (misplaced != null && misplaced > 0) {
            jdbcTemplate.update("delete from sub_menu_role where sub_menu_id in (select s.sub_menu_id from sub_menu_mst s "
                    + "join mst_menu m on m.menu_id = s.menu_id where upper(m.url) = '/PAYROLL')");
            jdbcTemplate.update("delete from sub_menu_mst where menu_id in (select menu_id from mst_menu where upper(url) = '/PAYROLL')");
        }
        // Slabs is no longer a menu entry (the page is still reachable from the rules); remove it from databases that have it
        jdbcTemplate.update("delete from sub_menu_role where sub_menu_id in (select sub_menu_id from sub_menu_mst "
                + "where upper(url) = '/PAYROLL/MASTERS/SLABS')");
        jdbcTemplate.update("delete from sub_menu_mst where upper(url) = '/PAYROLL/MASTERS/SLABS'");
        subMenu(0, "Dashboard", "fa-solid fa-chart-line", "/payroll/dashboard", roles);
        subMenu(1, "Components", "fa-solid fa-puzzle-piece", "/payroll/masters/components", roles);
        subMenu(2, "Structures", "fa-solid fa-sitemap", "/payroll/masters/structures", roles);
        subMenu(3, "Structure rules", "fa-solid fa-list-check", "/payroll/masters/rules", roles);
        subMenu(4, "Leave types", "fa-solid fa-calendar-minus", "/payroll/masters/leave-types", roles);
        subMenu(5, "Leave policies", "fa-solid fa-scale-balanced", "/payroll/masters/leave-policies", roles);
        subMenu(6, "Pay rules", "fa-solid fa-gears", "/payroll/masters/settings", roles);
        subMenu(7, "Bill groups", "fa-solid fa-users-rectangle", "/payroll/bill-groups", roles);
        subMenu(8, "Assign components", "fa-solid fa-user-plus", "/payroll/masters/employee-components/assign", roles);
        subMenu(9, "Component grid", "fa-solid fa-table-cells", "/payroll/masters/employee-components/grid", roles);
        subMenu(10, "Leave balances", "fa-solid fa-calendar-check", "/payroll/masters/leave-balances", roles);
        subMenu(11, "Arrears", "fa-solid fa-clock-rotate-left", "/payroll/arrears", roles);
        subMenu(12, "Payroll runs", "fa-solid fa-money-check-dollar", "/payroll/runs", roles);
        subMenu(13, "Salary change", "fa-solid fa-arrow-trend-up", "/payroll/salary-change", roles);
        subMenu(14, "Roles & permissions", "fa-solid fa-user-shield", "/payroll/permissions", List.of("ROLE_ADMIN", "ROLE_MAHAIT_ADMIN"));
        subMenu(15, "Leave register", "fa-solid fa-table-list", "/payroll/leave-register", roles);
        subMenu(16, "Audit log", "fa-solid fa-clipboard-list", "/payroll/audit-log", roles);
        subMenu(17, "Bank master", "fa-solid fa-building-columns", "/payroll/masters/banks", roles);
        subMenu(18, "Bank branches", "fa-solid fa-location-dot", "/payroll/masters/bank-branches", roles);
        subMenu(19, "Employee bank accounts", "fa-solid fa-money-check", "/payroll/masters/employee-bank-accounts", roles);
        subMenu(20, "Bank advice (CSV)", "fa-solid fa-file-csv", "/payroll/bank-advice", roles);
    }

    private void subMenu(int seq, String label, String icon, String url, List<String> roles) {
        // the sequence number is part of the name so the entries list in the order the work is done
        String name = seq + ". " + label;
        jdbcTemplate.update("update sub_menu_mst set sub_menu_name_english = ?, sub_menu_name_marathi = ? where upper(url) = upper(?)",
                name, name, url);
        jdbcTemplate.update("""
                insert into sub_menu_mst (sub_menu_id, sub_menu_name_english, sub_menu_name_marathi, controller_name,
                                          url, icon, is_active, menu_id)
                select nextval('mstsubmenu_seq'), ?, ?, ?, ?, ?, 'Y', m.menu_id
                from mst_menu m
                where upper(m.url) = '/PAYROLL'
                  and not exists (select 1 from sub_menu_mst x where upper(x.url) = upper(?))
                """, name, name, name, url, icon, url);
        for (String role : roles) {
            jdbcTemplate.update("""
                    insert into sub_menu_role (sub_menu_id, id)
                    select s.sub_menu_id, r.id
                    from sub_menu_mst s
                    join roles r on upper(r.name) = ?
                    where upper(s.url) = upper(?)
                      and not exists (select 1 from sub_menu_role x where x.sub_menu_id = s.sub_menu_id and x.id = r.id)
                    """, role, url);
        }
    }

    private void menu(String name, String icon, String url, List<String> roles) {
        jdbcTemplate.update("""
                insert into mst_menu (menu_name_english, menu_name_marathi, is_active, icon, url, is_sub_menu)
                select ?, ?, 'Y', ?, ?, 1
                where not exists (select 1 from mst_menu where upper(url) = upper(?))
                """, name, name, icon, url, url);
        for (String role : roles) {
            jdbcTemplate.update("""
                    insert into menu_role (menu_id, id)
                    select m.menu_id, r.id
                    from mst_menu m
                    join roles r on upper(r.name) = ?
                    where upper(m.url) = upper(?)
                      and not exists (select 1 from menu_role mr where mr.menu_id = m.menu_id and mr.id = r.id)
                    """, role, url);
        }
    }
}
