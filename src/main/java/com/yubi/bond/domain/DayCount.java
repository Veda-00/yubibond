package com.yubi.bond.domain;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;

/**
 * Supported day-count conventions for coupon bonds.
 *
 * <p>Accrual fractions are always computed as DC(prevCoupon, settlement) / DC(prevCoupon, nextCoupon),
 * with the SAME convention in numerator and denominator. This guarantees the fraction is in [0,1] and that
 * accrued interest equals exactly one full coupon on the next coupon date.
 *
 * <p>Coverage is deliberately limited to the three conventions below. Stub periods are unsupported for all of them.
 *
 * <p>ACT/365F and ACT/360 are money-market conventions whose period fraction is not defined by the period
 * itself (e.g. 184*2/365 &gt; 1). They are REJECTED rather than approximated.
 */
public enum DayCount {
    /**
     * Actual/Actual (ICMA) for REGULAR coupon periods only: actual days in the numerator and actual days in the
     * (regular) coupon period in the denominator. Irregular periods (short/long first or last coupon, i.e. stub
     * periods) are NOT supported: the ICMA quasi-coupon-date rules for stubs are not implemented, and the engine
     * cannot detect that a real bond has a stub, so callers must only submit bonds with regular schedules.
     */
    ACT_ACT_ICMA {
        @Override
        public long days(LocalDate from, LocalDate to) {
            return java.time.temporal.ChronoUnit.DAYS.between(from, to);
        }
    },
    /** 30/360 Bond Basis (ISDA 2006 4.16(f)). No February end-of-month adjustment. */
    THIRTY_360_BOND_BASIS {
        @Override
        public long days(LocalDate from, LocalDate to) {
            int d1 = from.getDayOfMonth();
            int d2 = to.getDayOfMonth();
            if (d1 == 31) {
                d1 = 30;
            }
            if (d2 == 31 && d1 >= 30) {
                d2 = 30;
            }
            return 360L * (to.getYear() - from.getYear())
                    + 30L * (to.getMonthValue() - from.getMonthValue())
                    + (d2 - d1);
        }
    },
    /** 30E/360 (Eurobond basis). */
    THIRTY_E_360 {
        @Override
        public long days(LocalDate from, LocalDate to) {
            int d1 = Math.min(from.getDayOfMonth(), 30);
            int d2 = Math.min(to.getDayOfMonth(), 30);
            return 360L * (to.getYear() - from.getYear())
                    + 30L * (to.getMonthValue() - from.getMonthValue())
                    + (d2 - d1);
        }
    };

    /** Day count between two dates under this convention (from inclusive, to exclusive). */
    public abstract long days(LocalDate from, LocalDate to);

    public static DayCount parse(String text) {
        if (text == null || text.isBlank()) {
            throw new InvalidBondException("dayCount is required. Supported: " + Arrays.toString(values()));
        }
        String key = text.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace('/', '_');
        for (DayCount dc : values()) {
            if (dc.name().equals(key)) {
                return dc;
            }
        }
        throw new InvalidBondException("Unsupported day-count convention '" + text
                + "'. Supported: " + Arrays.toString(values())
                + " (ACT/365F and ACT/360 are not supported for coupon-period accrual)");
    }
}
