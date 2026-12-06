package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/**
 * Immutable, validated bond definition (bullet bond, redeemed at par on maturity).
 *
 * <p>Schedule assumption: coupon dates are anchored on the maturity date and generated backwards in
 * steps of 12/frequency months (k * step months from maturity, never iteratively), so month-end and
 * leap-day handling is consistent. Only REGULAR coupon periods are modelled: stub (short/long first or last)
 * periods, issue-date-based schedules and business-day adjustment are unsupported.
 * A coupon rate of zero denotes a zero-coupon bond; frequency then only defines the yield compounding.
 */
public record BondSpec(BigDecimal faceValue, BigDecimal couponRate, int frequency,
                       LocalDate maturityDate, DayCount dayCount) {

    public static final Set<Integer> SUPPORTED_FREQUENCIES = Set.of(1, 2, 4, 12);

    public BondSpec {
        if (faceValue == null || faceValue.signum() <= 0) {
            throw new InvalidBondException("faceValue must be > 0");
        }
        if (couponRate == null || couponRate.signum() < 0 || couponRate.compareTo(BigDecimal.ONE) > 0) {
            throw new InvalidBondException("couponRate must be a decimal fraction in [0, 1] (e.g. 0.05 for 5%)");
        }
        if (!SUPPORTED_FREQUENCIES.contains(frequency)) {
            throw new InvalidBondException("frequency must be one of " + SUPPORTED_FREQUENCIES
                    + " payments per year, got " + frequency);
        }
        if (maturityDate == null) {
            throw new InvalidBondException("maturityDate is required");
        }
        if (dayCount == null) {
            throw new InvalidBondException("dayCount is required");
        }
    }

    public boolean isZeroCoupon() {
        return couponRate.signum() == 0;
    }

    public int monthsPerPeriod() {
        return 12 / frequency;
    }
}
