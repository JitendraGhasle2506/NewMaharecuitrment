package com.maharecruitment.gov.in.invoice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Resource rate build-up used by proforma and tax invoices.
 *
 * <pre>
 * New base rate            = CTC / (1 - agency%)
 * Agency margin            = base * agency%
 * MahaIT service charges   = base * MahaIT%
 * Resource man-month rate  = CTC + agency margin + MahaIT service charges
 * </pre>
 *
 * With agency 20% and MahaIT 10% this equals CTC / 0.80 and CTC * 1.375. GST is applied to the man-month
 * rate by the invoice GST calculation.
 */
public final class ManpowerMarginFormula {

    private static final int WORKING_SCALE = 10;

    private ManpowerMarginFormula() {
    }

    public record Result(BigDecimal ctc, BigDecimal baseRate, BigDecimal agencyMargin,
            BigDecimal mahaItServiceCharges, BigDecimal resourceRate) {
    }

    /**
     * @param ctc                the CTC amount to price (monthly CTC, or CTC prorated for the days worked)
     * @param agencyMultiplier   agency margin as a fraction (0.20 = 20%)
     * @param mahaItMultiplier   MahaIT service charge as a fraction (0.10 = 10%)
     */
    public static Result compute(BigDecimal ctc, BigDecimal agencyMultiplier, BigDecimal mahaItMultiplier) {
        BigDecimal retained = BigDecimal.ONE.subtract(agencyMultiplier);
        if (retained.signum() <= 0) {
            throw new IllegalArgumentException("Agency margin must be below 100%.");
        }
        BigDecimal baseRate = ctc.divide(retained, WORKING_SCALE, RoundingMode.HALF_UP);
        BigDecimal agencyMargin = baseRate.multiply(agencyMultiplier).setScale(2, RoundingMode.HALF_UP);
        BigDecimal mahaItCharges = baseRate.multiply(mahaItMultiplier).setScale(2, RoundingMode.HALF_UP);
        BigDecimal resourceRate = ctc.add(agencyMargin).add(mahaItCharges).setScale(2, RoundingMode.HALF_UP);
        return new Result(ctc.setScale(2, RoundingMode.HALF_UP), baseRate.setScale(2, RoundingMode.HALF_UP),
                agencyMargin, mahaItCharges, resourceRate);
    }
}
