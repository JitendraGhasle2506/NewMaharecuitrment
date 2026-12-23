package com.maharecruitment.gov.in.invoice.service;

import java.math.BigDecimal;

/** Monthly resource price, before GST, headcount or proration. */
public final class ManpowerMarginFormula {
    private ManpowerMarginFormula() {}

    public static GrRateService.Price compute(BigDecimal ctc, GrRateService.Config config) {
        if (ctc == null || ctc.signum() <= 0) {
            throw new IllegalArgumentException("Manpower salary must be positive.");
        }
        BigDecimal agency = ctc.multiply(config.agency()).divide(config.salary(), config.scale(), config.mode());
        BigDecimal mahaIt = ctc.multiply(config.mahaIt()).divide(config.salary(), config.scale(), config.mode());
        return new GrRateService.Price(agency, mahaIt, ctc.add(agency).add(mahaIt));
    }
}
