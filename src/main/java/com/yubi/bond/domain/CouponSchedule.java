package com.yubi.bond.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Coupon dates around a settlement date.
 *
 * <p>previousCoupon is the latest scheduled date <= settlement; nextCoupon the earliest date > settlement.
 * A coupon falling exactly ON the settlement date is treated as already paid (excluded, accrued = 0).
 */
public record CouponSchedule(LocalDate previousCoupon, LocalDate nextCoupon, List<LocalDate> futureDates) {

    /** Hard cap on remaining cash flows (100 years of monthly coupons). */
    public static final int MAX_FLOWS = 1200;

    public static CouponSchedule build(BondSpec spec, LocalDate settlement) {
        if (settlement == null) {
            throw new InvalidBondException("settlementDate is required");
        }
        LocalDate maturity = spec.maturityDate();
        if (!settlement.isBefore(maturity)) {
            throw new InvalidBondException("settlementDate (" + settlement
                    + ") must be strictly before maturityDate (" + maturity + ")");
        }
        int step = spec.monthsPerPeriod();
        List<LocalDate> future = new ArrayList<>();
        int k = 0;
        LocalDate d = maturity;
        while (d.isAfter(settlement)) {
            future.add(d);
            if (future.size() > MAX_FLOWS) {
                throw new InvalidBondException("Remaining term exceeds the supported maximum of "
                        + MAX_FLOWS + " cash flows");
            }
            k++;
            d = maturity.minusMonths((long) k * step);
        }
        Collections.reverse(future);
        return new CouponSchedule(d, future.get(0), List.copyOf(future));
    }
}
