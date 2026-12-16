package com.maharecruitment.gov.in.invoice.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class ManpowerMarginFormulaTest {

    @Test
    void twentyPercentAgencyAndTenPercentMahaItMatchTheSimplifiedFormulas() {
        var result = ManpowerMarginFormula.compute(new BigDecimal("34432"),
                new BigDecimal("0.20"), new BigDecimal("0.10"));

        assertThat(result.baseRate()).isEqualByComparingTo("43040.00");
        assertThat(result.agencyMargin()).isEqualByComparingTo("8608.00");
        assertThat(result.mahaItServiceCharges()).isEqualByComparingTo("4304.00");
        assertThat(result.resourceRate()).isEqualByComparingTo("47344.00");
        BigDecimal gst = result.resourceRate().multiply(new BigDecimal("0.18"));
        assertThat(gst).isEqualByComparingTo("8521.92");
        assertThat(result.resourceRate().add(gst)).isEqualByComparingTo("55865.92");
    }

    @Test
    void rateMasterPercentagesDriveTheBaseRate() {
        var result = ManpowerMarginFormula.compute(new BigDecimal("30000"),
                new BigDecimal("0.10"), new BigDecimal("0.10"));

        assertThat(result.baseRate()).isEqualByComparingTo("33333.33");
        assertThat(result.agencyMargin()).isEqualByComparingTo("3333.33");
        assertThat(result.mahaItServiceCharges()).isEqualByComparingTo("3333.33");
        assertThat(result.resourceRate()).isEqualByComparingTo("36666.66");
    }

    @Test
    void agencyMarginOfOneHundredPercentIsRejected() {
        assertThatThrownBy(() -> ManpowerMarginFormula.compute(BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
