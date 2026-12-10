package com.maharecruitment.gov.in.payroll.web;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import com.maharecruitment.gov.in.payroll.entity.PayrollSetting;
import com.maharecruitment.gov.in.payroll.repository.PayrollSettingRepository;
import com.maharecruitment.gov.in.payroll.service.PayrollAccessService;

/** Attendance-to-pay rules: how days become paid days and loss of pay. Values are edited here, never in code. */
@Controller
@RequestMapping("/payroll/masters/settings")
public class PayrollSettingMasterController extends AbstractMasterController<PayrollSetting, String> {

    private final PayrollSettingRepository repository;

    public PayrollSettingMasterController(PayrollAccessService access, PayrollSettingRepository repository) {
        super(access);
        this.repository = repository;
    }

    @Override
    protected String basePath() {
        return "/payroll/masters/settings";
    }

    @Override
    protected String title() {
        return "Payroll Rules (Attendance to Pay)";
    }

    @Override
    protected String subtitle() {
        return "How attendance becomes paid days and loss of pay. The values in force are saved on each run.";
    }

    @Override
    protected String tab() {
        return "settings";
    }

    @Override
    protected boolean canCreate() {
        return false;
    }

    @Override
    protected boolean canToggle() {
        return false;
    }

    @Override
    protected JpaRepository<PayrollSetting, String> repository() {
        return repository;
    }

    @Override
    protected List<PayrollSetting> findAll() {
        return repository.findAll().stream().sorted((a, b) -> a.getKey().compareTo(b.getKey())).toList();
    }

    @Override
    protected List<String> columns() {
        return List.of("Setting", "Value", "Meaning");
    }

    @Override
    protected List<String> cells(PayrollSetting setting) {
        return List.of(setting.getKey(), setting.getValue(), dash(setting.getDescription()));
    }

    @Override
    protected List<MasterPage.Field> fields(PayrollSetting editing) {
        if (editing == null) {
            return List.of();
        }
        MasterPage.Field value = editing.getAllowedValues() == null || editing.getAllowedValues().isBlank()
                ? MasterPage.Field.text("value", "Value", editing.getValue(), true, editing.getDescription())
                : MasterPage.Field.select("value", "Value", editing.getValue(), true, editing.getDescription(),
                        Arrays.stream(editing.getAllowedValues().split(","))
                                .map(v -> new MasterPage.Option(v.trim(), v.trim())).toList());
        return List.of(MasterPage.Field.readOnlyText("key", "Setting", editing.getKey(), null), value);
    }

    @Override
    protected PayrollSetting newEntity() {
        return new PayrollSetting();
    }

    @Override
    protected String idText(PayrollSetting entity) {
        return entity.getKey();
    }

    @Override
    protected String parseId(String raw) {
        return raw;
    }

    @Override
    protected void apply(PayrollSetting setting, Map<String, String> params) {
        String value = required(params, "value", "Value");
        if (setting.getAllowedValues() != null && !setting.getAllowedValues().isBlank()
                && Arrays.stream(setting.getAllowedValues().split(",")).noneMatch(v -> v.trim().equals(value))) {
            throw new IllegalArgumentException("Value must be one of " + setting.getAllowedValues());
        }
        setting.setValue(value);
    }
}
