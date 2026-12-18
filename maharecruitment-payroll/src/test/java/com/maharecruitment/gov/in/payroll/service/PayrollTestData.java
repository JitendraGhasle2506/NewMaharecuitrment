package com.maharecruitment.gov.in.payroll.service;

import java.math.BigDecimal;
import java.util.List;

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

final class PayrollTestData {
    private final PayComponentRepository componentRepository;
    private final SalaryStructureRepository structureRepository;
    private final StructureRuleRepository ruleRepository;
    private final PayrollLeaveTypeRepository leaveTypeRepository;
    private final PayrollSettingRepository settingRepository;
    private final RolePermissionRepository permissionRepository;

    PayrollTestData(
            PayComponentRepository componentRepository,
            SalaryStructureRepository structureRepository,
            StructureRuleRepository ruleRepository,
            PayrollLeaveTypeRepository leaveTypeRepository,
            PayrollSettingRepository settingRepository,
            RolePermissionRepository permissionRepository) {
        this.componentRepository = componentRepository;
        this.structureRepository = structureRepository;
        this.ruleRepository = ruleRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.settingRepository = settingRepository;
        this.permissionRepository = permissionRepository;
    }

    void insert() {
        seedSettings();
        seedStructure();
        seedLeaveTypes();
        seedPermissions();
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
}
