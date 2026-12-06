package com.yubi.bond.domain;

import static com.yubi.bond.domain.TestBonds.bd;
import static com.yubi.bond.domain.TestBonds.bond;
import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class BondPricerTest {
    private final BondPricer pricer = new BondPricer();
    private static final MathContext MC = new MathContext(50);

    private static BondSpec excelBond() {
        return bond("100", "0.0575", 2, LocalDate.of(2017, 11, 15), DayCount.THIRTY_360_BOND_BASIS);
    }

    // ---- reference values ------------------------------------------------------------------

    @Test
    void matchesPublishedExcelPriceExample() {
        // Excel docs: PRICE(15-Feb-2008, 15-Nov-2017, 5.75%, 6.5%, 100, 2, 0) = 94.63436162
        BondValuation v = pricer.value(excelBond(), LocalDate.of(2008, 2, 15), bd("0.065"));
        assertEquals(bd("94.63436162"), v.cleanPrice());
        assertEquals(bd("1.43750000"), v.accruedInterest());
        assertEquals(bd("96.07186162"), v.dirtyPrice());
        assertEquals(bd("94.634362"), v.cleanPricePer100());
        assertEquals(20, v.cashFlows().size());
    }

    @Test
    void settlementOnCouponDateMatchesIndependentIntegerPowerReference() {
        // 3y annual 5% bond, yield 6%, settled on a coupon date: classic closed form with integer powers only.
        BondSpec b = bond("1000", "0.05", 1, LocalDate.of(2029, 3, 15), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2026, 3, 15), bd("0.06"));
        BigDecimal one06 = bd("1.06");
        BigDecimal expected = bd("50").divide(one06, MC)
                .add(bd("50").divide(one06.pow(2), MC), MC)
                .add(bd("1050").divide(one06.pow(3), MC), MC)
                .setScale(8, RoundingMode.HALF_UP);
        assertEquals(expected, v.dirtyPrice());
        assertEquals(0, v.accruedInterest().signum());
        assertEquals(v.dirtyPrice(), v.cleanPrice());
        assertEquals(bd("973.27"), v.cleanPrice().setScale(2, RoundingMode.HALF_UP)); // exact: 973.269880505...
    }

    // ---- zero coupon -------------------------------------------------------------------------

    @Test
    void zeroCouponPriceAccruedAndDuration() {
        BondSpec z = bond("1000", "0", 1, LocalDate.of(2031, 12, 6), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(z, LocalDate.of(2026, 12, 6), bd("0.07"));
        BigDecimal expected = bd("1000").divide(bd("1.07").pow(5), MC).setScale(8, RoundingMode.HALF_UP);
        assertEquals(expected, v.dirtyPrice());
        assertEquals(0, v.accruedInterest().signum());
        assertEquals(v.dirtyPrice(), v.cleanPrice());
        assertEquals(0, v.macaulayDuration().compareTo(bd("5")));
        assertEquals(5, v.cashFlows().size());
        assertTrue(v.cashFlows().stream().limit(4).allMatch(c -> c.total().signum() == 0));
        assertEquals(0, v.cashFlows().get(4).total().compareTo(bd("1000")));
    }

    @Test
    void zeroCouponMidPeriodHasNoAccruedAndFractionalDiscounting() {
        BondSpec z = bond("100", "0", 2, LocalDate.of(2030, 6, 30), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(z, LocalDate.of(2026, 10, 15), bd("0.05"));
        assertEquals(0, v.accruedInterest().signum());
        // cross-check with double math: time to maturity measured via period fraction
        long num = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 30).minusMonths(6), LocalDate.of(2026, 10, 15));
        long den = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.of(2026, 12, 30).minusMonths(6), LocalDate.of(2026, 12, 30));
        double w = 1.0 - (double) num / den;
        int n = v.cashFlows().size();
        double expected = 100.0 / Math.pow(1.025, w + n - 1);
        assertEquals(expected, v.dirtyPrice().doubleValue(), 1e-8); // reported value is rounded to 8 dp
    }

    // ---- frequencies / invariants ---------------------------------------------------------------

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 12})
    void priceIsParWhenYieldEqualsCouponOnACouponDate(int freq) {
        BondSpec b = bond("100", "0.06", freq, LocalDate.of(2032, 9, 30), DayCount.ACT_ACT_ICMA);
        LocalDate settle = LocalDate.of(2032, 9, 30).minusMonths(12L * 5);
        BondValuation v = pricer.value(b, settle, bd("0.06"));
        assertEquals(0, v.cleanPricePer100().compareTo(bd("100")), "freq " + freq);
        assertEquals(0, v.accruedInterest().signum());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 4, 12})
    void cleanPlusAccruedEqualsDirtyExactlyAndPrincipalRepaidOnce(int freq) {
        BondSpec b = bond("250000", "0.0725", freq, LocalDate.of(2033, 1, 31), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2026, 12, 6), bd("0.0613"));
        assertEquals(0, v.cleanPrice().add(v.accruedInterest()).compareTo(v.dirtyPrice()));
        BigDecimal principal = v.cashFlows().stream().map(CashFlow::principal).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, principal.compareTo(bd("250000")));
        assertEquals(1, v.cashFlows().stream().filter(c -> c.principal().signum() != 0).count());
        CashFlow last = v.cashFlows().get(v.cashFlows().size() - 1);
        assertEquals(LocalDate.of(2033, 1, 31), last.date());
        assertEquals(0, last.principal().compareTo(bd("250000")));
        assertTrue(v.cashFlows().stream().allMatch(c -> c.date().isAfter(LocalDate.of(2026, 12, 6))));
    }

    @ParameterizedTest
    @EnumSource(DayCount.class)
    void priceStrictlyDecreasesAsYieldRises(DayCount dc) {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2034, 3, 31), dc);
        LocalDate settle = LocalDate.of(2026, 12, 6);
        BigDecimal prev = null;
        for (int bps = 0; bps <= 2000; bps += 25) {
            BigDecimal p = pricer.value(b, settle, bd("0.0001").multiply(BigDecimal.valueOf(bps))).dirtyPrice();
            if (prev != null) {
                assertTrue(p.compareTo(prev) < 0, dc + " bps=" + bps);
            }
            prev = p;
        }
    }

    @Test
    void premiumDiscountParRelationshipsAtCouponDate() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2031, 6, 15), DayCount.ACT_ACT_ICMA);
        LocalDate settle = LocalDate.of(2026, 6, 15);
        assertTrue(pricer.value(b, settle, bd("0.04")).cleanPricePer100().compareTo(bd("100")) > 0);
        assertTrue(pricer.value(b, settle, bd("0.06")).cleanPricePer100().compareTo(bd("100")) < 0);
        assertEquals(0, pricer.value(b, settle, bd("0.05")).cleanPricePer100().compareTo(bd("100")));
    }

    @Test
    void zeroYieldPriceEqualsSumOfAllRemainingCashFlows() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2029, 6, 15), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2026, 6, 15), BigDecimal.ZERO);
        assertEquals(0, v.dirtyPrice().compareTo(bd("115"))); // 6 coupons of 2.5 + 100
    }

    @Test
    void negativeYieldGivesPriceAbovePrincipalPlusCoupons() {
        BondSpec b = bond("100", "0.02", 1, LocalDate.of(2029, 6, 15), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2026, 6, 15), bd("-0.005"));
        assertTrue(v.dirtyPrice().compareTo(bd("106")) > 0);
    }

    @Test
    void accruedInterestIsMonotonicWithinPeriodAndNeverExceedsCoupon() {
        BondSpec b = bond("100", "0.06", 2, LocalDate.of(2030, 8, 31), DayCount.THIRTY_360_BOND_BASIS);
        BigDecimal prev = BigDecimal.valueOf(-1);
        for (LocalDate d = LocalDate.of(2027, 8, 31); d.isBefore(LocalDate.of(2028, 2, 29)); d = d.plusDays(1)) {
            BigDecimal acc = pricer.value(b, d, bd("0.05")).accruedInterest();
            assertTrue(acc.compareTo(prev) >= 0, d.toString());
            assertTrue(acc.compareTo(bd("3")) <= 0, d.toString());
            prev = acc;
        }
    }

    // ---- leap years / month-end / boundaries --------------------------------------------------------

    @Test
    void leapYearActActAccruedUsesActualPeriodLength() {
        // annual 5%, period 2023-03-01 -> 2024-03-01 has 366 days; settle 2023-09-01 is 184 days in.
        BondSpec b = bond("100", "0.05", 1, LocalDate.of(2024, 3, 1), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2023, 9, 1), bd("0.04"));
        assertEquals(bd("2.51366120"), v.accruedInterest()); // 5 * 184 / 366
        assertEquals(1, v.cashFlows().size());
        assertEquals(0, v.cashFlows().get(0).total().compareTo(bd("105")));
    }

    @Test
    void monthEndBondPricesWithoutErrorAcrossFebruaryAndKeepsAccruedBelowCoupon() {
        BondSpec b = bond("100", "0.06", 2, LocalDate.of(2030, 8, 31), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2029, 12, 31), bd("0.05"));
        assertEquals(LocalDate.of(2029, 8, 31), v.previousCouponDate());
        assertEquals(LocalDate.of(2030, 2, 28), v.nextCouponDate());
        assertTrue(v.accruedInterest().compareTo(bd("3")) < 0);
        assertEquals(2, v.cashFlows().size());
    }

    @Test
    void settlementOnCouponDateHasZeroAccruedAndExcludesThatCoupon() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2028, 12, 15), bd("0.05"));
        assertEquals(0, v.accruedInterest().signum());
        assertEquals(LocalDate.of(2029, 6, 15), v.cashFlows().get(0).date());
        assertEquals(3, v.cashFlows().size());
    }

    @Test
    void dayBeforeCouponAccruesAlmostFullCoupon() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2028, 12, 14), bd("0.05"));
        // period 2028-06-15 -> 2028-12-15 = 183 days; accrued 182/183 of 2.5
        assertEquals(bd("2.5").multiply(bd("182")).divide(bd("183"), MC).setScale(8, RoundingMode.HALF_UP),
                v.accruedInterest());
        assertEquals(LocalDate.of(2028, 12, 15), v.cashFlows().get(0).date());
    }

    @Test
    void oneDayBeforeMaturityHasSingleFlowOfCouponPlusPrincipal() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2030, 6, 14), bd("0.05"));
        assertEquals(1, v.cashFlows().size());
        assertEquals(0, v.cashFlows().get(0).total().compareTo(bd("102.5")));
        // discounted over 1/183 of a period: dirty slightly below 102.5, accrued slightly below 2.5
        assertTrue(v.dirtyPrice().compareTo(bd("102.5")) < 0);
        assertTrue(v.dirtyPrice().compareTo(bd("102.4")) > 0);
    }

    @Test
    void settlementOnOrAfterMaturityRejected() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        assertThrows(InvalidBondException.class, () -> pricer.value(b, LocalDate.of(2030, 6, 15), bd("0.05")));
        assertThrows(InvalidBondException.class, () -> pricer.value(b, LocalDate.of(2030, 6, 16), bd("0.05")));
    }

    // ---- yield validation -----------------------------------------------------------------------------

    @Test
    void invalidYieldsRejected() {
        BondSpec b = excelBond();
        LocalDate s = LocalDate.of(2008, 2, 15);
        assertThrows(InvalidBondException.class, () -> pricer.value(b, s, null));
        assertThrows(InvalidBondException.class, () -> pricer.value(b, s, bd("-1")));
        assertThrows(InvalidBondException.class, () -> pricer.value(b, s, bd("-2")));
        assertThrows(InvalidBondException.class, () -> pricer.value(b, s, bd("10.0001")));
        assertDoesNotThrow(() -> pricer.value(b, s, bd("10")));
    }

    // ---- rounding / precision --------------------------------------------------------------------------

    @Test
    void roundingScalesAndDeterminism() {
        BondSpec b = bond("100", "0.07", 12, LocalDate.of(2029, 5, 20), DayCount.ACT_ACT_ICMA);
        BondValuation v1 = pricer.value(b, LocalDate.of(2026, 12, 6), bd("0.0615"));
        BondValuation v2 = pricer.value(b, LocalDate.of(2026, 12, 6), bd("0.0615"));
        assertEquals(v1, v2);
        assertEquals(8, v1.dirtyPrice().scale());
        assertEquals(8, v1.cleanPrice().scale());
        assertEquals(6, v1.cleanPricePer100().scale());
        // monthly coupon 100 * 0.07 / 12 = 0.583333... rounded HALF_UP to 8 dp
        assertEquals(bd("0.58333333"), v1.cashFlows().get(0).coupon());
    }

    @Test
    void largeFaceValueKeepsFullPrecision() {
        BondSpec b = bond("999999999999.99", "0.0425", 2, LocalDate.of(2036, 4, 30), DayCount.THIRTY_E_360);
        BondValuation v = pricer.value(b, LocalDate.of(2026, 12, 6), bd("0.0399"));
        assertEquals(0, v.cleanPrice().add(v.accruedInterest()).compareTo(v.dirtyPrice()));
        assertTrue(v.dirtyPrice().compareTo(bd("999999999999.99")) > 0);
    }

    // ---- cash-flow generation -----------------------------------------------------------------------------

    @Test
    void cashFlowsAreOrderedConstantCouponAndFinalIncludesPrincipal() {
        BondSpec b = bond("1000", "0.06", 4, LocalDate.of(2029, 2, 28), DayCount.ACT_ACT_ICMA);
        BondValuation v = pricer.value(b, LocalDate.of(2026, 12, 6), bd("0.05"));
        List<CashFlow> f = v.cashFlows();
        for (int i = 0; i < f.size(); i++) {
            assertEquals(i + 1, f.get(i).period());
            assertEquals(0, f.get(i).coupon().compareTo(bd("15")));
            if (i > 0) {
                assertTrue(f.get(i).date().isAfter(f.get(i - 1).date()));
            }
        }
        assertEquals(0, f.get(f.size() - 1).total().compareTo(bd("1015")));
    }

    // ---- duration / convexity / sensitivity -------------------------------------------------------------

    @Test
    void couponBondMacaulayDurationBetweenZeroAndMaturityAndModifiedRelation() {
        BondSpec b = excelBond();
        BondValuation v = pricer.value(b, LocalDate.of(2008, 2, 15), bd("0.065"));
        assertTrue(v.macaulayDuration().compareTo(bd("0")) > 0);
        assertTrue(v.macaulayDuration().compareTo(bd("9.75")) < 0); // < time to maturity
        BigDecimal expectedMod = v.macaulayDuration().divide(bd("1.0325"), MC).setScale(6, RoundingMode.HALF_UP);
        assertEquals(0, v.modifiedDuration().setScale(6, RoundingMode.HALF_UP).compareTo(expectedMod));
        assertTrue(v.convexity().signum() > 0);
        assertTrue(v.dv01().signum() > 0);
    }

    @Test
    void modifiedDurationAndConvexityMatchFiniteDifferencesOfDirtyPrice() {
        // Large face value so that 8-dp rounding noise is negligible in the second difference (/h^2 = 1e-8).
        BondSpec b = bond("1000000000", "0.055", 2, LocalDate.of(2034, 9, 30), DayCount.ACT_ACT_ICMA);
        LocalDate s = LocalDate.of(2026, 12, 6);
        BigDecimal y = bd("0.061");
        BigDecimal h = bd("0.0001");
        BigDecimal p0 = pricer.value(b, s, y).dirtyPrice();
        BigDecimal pUp = pricer.value(b, s, y.add(h)).dirtyPrice();
        BigDecimal pDn = pricer.value(b, s, y.subtract(h)).dirtyPrice();
        double modFd = -(pUp.subtract(pDn).doubleValue()) / (2 * h.doubleValue() * p0.doubleValue());
        double convFd = (pUp.add(pDn).subtract(p0.multiply(bd("2"))).doubleValue())
                / (h.doubleValue() * h.doubleValue() * p0.doubleValue());
        BondValuation v = pricer.value(b, s, y);
        assertEquals(modFd, v.modifiedDuration().doubleValue(), 1e-5);
        assertEquals(convFd, v.convexity().doubleValue(), 5e-3);
        // DV01 (derivative-based, per 1bp) equals the central-difference price change per 1bp
        double dv01Fd = (pDn.doubleValue() - pUp.doubleValue()) / 2.0;
        assertEquals(dv01Fd, v.dv01().doubleValue(), 1.0); // O(h^3) truncation, ~0.2 on ~6e5
    }

    @Test
    void sensitivityRepricesAndApproximationIsCloseForSmallShifts() {
        BondSpec b = bond("100", "0.055", 2, LocalDate.of(2034, 9, 30), DayCount.ACT_ACT_ICMA);
        LocalDate s = LocalDate.of(2026, 12, 6);
        List<SensitivityPoint> pts = pricer.sensitivity(b, s, bd("0.061"), List.of(-100, -1, 0, 1, 100));
        assertEquals(5, pts.size());
        assertEquals(0, pts.get(2).dirtyChangePct().signum());
        assertTrue(pts.get(0).dirtyChangePct().signum() > 0);
        assertTrue(pts.get(4).dirtyChangePct().signum() < 0);
        assertTrue(pts.get(0).dirtyChangePct().abs().compareTo(pts.get(4).dirtyChangePct().abs()) > 0,
                "convexity: price gain for -100bp exceeds loss for +100bp");
        assertEquals(0, pts.get(3).yield().compareTo(bd("0.0611")));
        assertEquals(0.0, pts.get(3).dirtyChangePct().doubleValue() - pts.get(3).approxDirtyChangePct().doubleValue(), 1e-5);
        assertEquals(0.0, pts.get(4).dirtyChangePct().doubleValue() - pts.get(4).approxDirtyChangePct().doubleValue(), 0.1);
    }

    @Test
    void sensitivityRejectsEmptyShiftsAndInvalidShiftedYield() {
        BondSpec b = excelBond();
        LocalDate s = LocalDate.of(2008, 2, 15);
        assertThrows(InvalidBondException.class, () -> pricer.sensitivity(b, s, bd("0.05"), List.of()));
        assertThrows(InvalidBondException.class, () -> pricer.sensitivity(b, s, bd("0.05"), null));
        assertThrows(InvalidBondException.class, () -> pricer.sensitivity(b, s, bd("0.05"), List.of(-20000)));
    }
}
