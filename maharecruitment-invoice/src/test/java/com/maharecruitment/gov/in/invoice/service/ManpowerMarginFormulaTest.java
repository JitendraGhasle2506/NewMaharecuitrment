package com.maharecruitment.gov.in.invoice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.maharecruitment.gov.in.invoice.exception.TaxInvoiceException;
import com.maharecruitment.gov.in.master.entity.ManpowerDesignationRate;

class ManpowerMarginFormulaTest {
    private final GrRateService.Config config = new GrRateService.Config(new BigDecimal("80"),
            new BigDecimal("20"), BigDecimal.TEN, new BigDecimal("18"), 0, RoundingMode.HALF_UP);

    @Test
    void roundsMarginsBeforeAddingAndKeepsGstSeparate() {
        var result = config.calculate(new BigDecimal("24199"));
        assertThat(result.agencyMargin()).isEqualByComparingTo("6050");
        assertThat(result.mahaItMargin()).isEqualByComparingTo("3025");
        assertThat(result.rate()).isEqualByComparingTo("33274");
        // 2.50 and 1.25 become 3 and 1. The combined margin alone would not test the tie.
        assertThat(config.calculate(BigDecimal.TEN).agencyMargin()).isEqualByComparingTo("3");
        assertThat(config.calculate(new BigDecimal("12")).rate()).isEqualByComparingTo("17");
        assertThat(config.calculate(new BigDecimal("34432")).rate()).isEqualByComparingTo("47344");
    }

    @Test
    void independentSalaryAndConfigurableRounding() {
        var custom = new GrRateService.Config(new BigDecimal("75"), BigDecimal.TEN,
                new BigDecimal("5"), new BigDecimal("12"), 2, RoundingMode.DOWN);
        assertThat(custom.calculate(BigDecimal.TEN).rate()).isEqualByComparingTo("11.99");
        assertThatThrownBy(() -> new GrRateService.Config(BigDecimal.ZERO, BigDecimal.TEN,
                BigDecimal.TEN, BigDecimal.ZERO, 0, RoundingMode.HALF_UP)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyExplicitRoundingOverridesApplyToTheMatchingEffectiveRate() {
        var rate = ManpowerDesignationRate.builder().rateId(5L).grossMonthlyCtc(new BigDecimal("24199")).build();
        var approved = new BigDecimal("33273");
        var schedule = new GrRateService.Schedule(config, Map.of(5L, new GrRateService.Approval(approved, true)));
        assertThat(schedule.price(rate).rate()).isEqualByComparingTo(approved);
        assertThatThrownBy(() -> new GrRateService.Schedule(config,
                Map.of(5L, new GrRateService.Approval(approved, false))).price(rate))
                .isInstanceOf(TaxInvoiceException.class);
        rate.setGrossMonthlyCtc(new BigDecimal("30000"));
        assertThatThrownBy(() -> schedule.price(rate)).isInstanceOf(TaxInvoiceException.class);
        rate.setRateId(6L);
        assertThat(schedule.price(rate).rate()).isEqualByComparingTo("41250");
    }
}
