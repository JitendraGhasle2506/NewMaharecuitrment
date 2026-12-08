package com.maharecruitment.gov.in.payroll.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.maharecruitment.gov.in.payroll.entity.PayrollSetting;
import com.maharecruitment.gov.in.payroll.repository.PayrollSettingRepository;

@Service
@Transactional(readOnly = true)
public class PayrollSettingService {

    public static final String DAYS_BASIS = "DAYS_BASIS";
    public static final String AMOUNT_DECIMALS = "AMOUNT_DECIMALS";
    public static final String AUTO_ADJUST_ABSENT = "AUTO_ADJUST_ABSENT";
    public static final String LEAVE_FALLBACK = "LEAVE_FALLBACK";
    public static final String REQUIRE_MONTH_END = "REQUIRE_MONTH_END";

    private final PayrollSettingRepository repository;

    public PayrollSettingService(PayrollSettingRepository repository) {
        this.repository = repository;
    }

    public String get(String key, String defaultValue) {
        return repository.findById(key)
                .filter(PayrollSetting::isActive)
                .map(PayrollSetting::getValue)
                .orElse(defaultValue);
    }

    public boolean isYes(String key, boolean defaultValue) {
        return "Y".equalsIgnoreCase(get(key, defaultValue ? "Y" : "N"));
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    /** The settings that affect a run, written onto the run so a locked month stays explainable. */
    public String snapshot() {
        return DAYS_BASIS + "=" + get(DAYS_BASIS, "CALENDAR")
                + "; " + AMOUNT_DECIMALS + "=" + getInt(AMOUNT_DECIMALS, 0)
                + "; " + AUTO_ADJUST_ABSENT + "=" + get(AUTO_ADJUST_ABSENT, "N")
                + "; " + LEAVE_FALLBACK + "=" + get(LEAVE_FALLBACK, "N")
                + "; " + REQUIRE_MONTH_END + "=" + get(REQUIRE_MONTH_END, "Y");
    }
}
