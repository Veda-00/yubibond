package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pure-Java demo (no Spring): prices sample bonds and prints results. Run via `java -jar app.jar --demo`. */
public final class SampleRunner {

    private SampleRunner() {
    }

    public static void main(String[] args) {
        BondPricer pricer = new BondPricer();
        System.out.println("=== Sample 1: 5.75% semi-annual, 30/360, matures 2017-11-15, yield 6.5% ===");
        print(pricer.value(new BondSpec(new BigDecimal("100"), new BigDecimal("0.0575"), 2,
                        LocalDate.of(2017, 11, 15), DayCount.THIRTY_360_BOND_BASIS),
                LocalDate.of(2008, 2, 15), new BigDecimal("0.065")), false);

        System.out.println("=== Sample 2: 7.5% semi-annual, ACT/ACT ICMA, face 1,000,000, matures 2031-08-31, yield 6.8% ===");
        print(pricer.value(new BondSpec(new BigDecimal("1000000"), new BigDecimal("0.075"), 2,
                        LocalDate.of(2031, 8, 31), DayCount.ACT_ACT_ICMA),
                LocalDate.of(2026, 12, 8), new BigDecimal("0.068")), false);

        System.out.println("=== Sample 3: 5-year zero-coupon, annual compounding, yield 7% ===");
        print(pricer.value(new BondSpec(new BigDecimal("1000"), BigDecimal.ZERO, 1,
                        LocalDate.of(2031, 12, 6), DayCount.ACT_ACT_ICMA),
                LocalDate.of(2026, 12, 6), new BigDecimal("0.07")), true);
    }

    private static String s(BigDecimal x) {
        return x.toPlainString();
    }

    private static void print(BondValuation v, boolean flows) {
        System.out.println("  settlement          : " + v.settlementDate());
        System.out.println("  previous / next cpn : " + v.previousCouponDate() + " / " + v.nextCouponDate());
        System.out.println("  dirty price         : " + s(v.dirtyPrice()));
        System.out.println("  accrued interest    : " + s(v.accruedInterest()));
        System.out.println("  clean price         : " + s(v.cleanPrice()));
        System.out.println("  clean price per 100 : " + s(v.cleanPricePer100()));
        System.out.println("  Macaulay duration   : " + s(v.macaulayDuration()) + " yrs");
        System.out.println("  Modified duration   : " + s(v.modifiedDuration()));
        System.out.println("  Convexity           : " + s(v.convexity()));
        System.out.println("  DV01 (per 1bp)      : " + s(v.dv01()));
        System.out.println("  cash flows remaining: " + v.cashFlows().size());
        if (flows) {
            v.cashFlows().forEach(c -> System.out.println("    #" + c.period() + " " + c.date()
                    + " coupon=" + s(c.coupon()) + " principal=" + s(c.principal()) + " total=" + s(c.total())));
        }
        System.out.println();
    }
}
