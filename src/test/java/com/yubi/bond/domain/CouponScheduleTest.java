package com.yubi.bond.domain;

import static com.yubi.bond.domain.TestBonds.bond;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class CouponScheduleTest {

    @Test
    void semiAnnualScheduleAnchoredOnMaturity() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        CouponSchedule s = CouponSchedule.build(b, LocalDate.of(2028, 1, 10));
        assertEquals(LocalDate.of(2027, 12, 15), s.previousCoupon());
        assertEquals(LocalDate.of(2028, 6, 15), s.nextCoupon());
        assertEquals(List.of(LocalDate.of(2028, 6, 15), LocalDate.of(2028, 12, 15),
                LocalDate.of(2029, 6, 15), LocalDate.of(2029, 12, 15), LocalDate.of(2030, 6, 15)), s.futureDates());
    }

    @Test
    void couponOnSettlementDateIsAlreadyPaidAndExcluded() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        CouponSchedule s = CouponSchedule.build(b, LocalDate.of(2028, 6, 15));
        assertEquals(LocalDate.of(2028, 6, 15), s.previousCoupon());
        assertEquals(LocalDate.of(2028, 12, 15), s.nextCoupon());
        assertEquals(4, s.futureDates().size());
    }

    @Test
    void monthEndMaturityUsesClampedDatesWithoutDrift() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 8, 31), DayCount.ACT_ACT_ICMA);
        CouponSchedule s = CouponSchedule.build(b, LocalDate.of(2029, 9, 1));
        assertEquals(List.of(LocalDate.of(2030, 2, 28), LocalDate.of(2030, 8, 31)), s.futureDates());
        assertEquals(LocalDate.of(2029, 8, 31), s.previousCoupon());
        // going further back the 31st is restored (no iterative drift to the 28th)
        CouponSchedule s2 = CouponSchedule.build(b, LocalDate.of(2029, 1, 1));
        assertEquals(LocalDate.of(2028, 8, 31), s2.previousCoupon());
        assertEquals(List.of(LocalDate.of(2029, 2, 28), LocalDate.of(2029, 8, 31),
                LocalDate.of(2030, 2, 28), LocalDate.of(2030, 8, 31)), s2.futureDates());
    }

    @Test
    void leapDayMaturityAndLeapYearCouponDate() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2028, 8, 31), DayCount.ACT_ACT_ICMA);
        CouponSchedule s = CouponSchedule.build(b, LocalDate.of(2027, 9, 1));
        assertEquals(List.of(LocalDate.of(2028, 2, 29), LocalDate.of(2028, 8, 31)), s.futureDates());

        BondSpec leap = bond("100", "0.05", 1, LocalDate.of(2028, 2, 29), DayCount.ACT_ACT_ICMA);
        CouponSchedule s2 = CouponSchedule.build(leap, LocalDate.of(2026, 6, 1));
        assertEquals(List.of(LocalDate.of(2027, 2, 28), LocalDate.of(2028, 2, 29)), s2.futureDates());
        assertEquals(LocalDate.of(2026, 2, 28), s2.previousCoupon());
    }

    @Test
    void quarterlyAndMonthlyCounts() {
        BondSpec q = bond("100", "0.05", 4, LocalDate.of(2030, 1, 15), DayCount.ACT_ACT_ICMA);
        assertEquals(12, CouponSchedule.build(q, LocalDate.of(2027, 1, 15)).futureDates().size());
        BondSpec m = bond("100", "0.05", 12, LocalDate.of(2030, 1, 15), DayCount.ACT_ACT_ICMA);
        assertEquals(36, CouponSchedule.build(m, LocalDate.of(2027, 1, 15)).futureDates().size());
    }

    @Test
    void settlementAtOrAfterMaturityRejected() {
        BondSpec b = bond("100", "0.05", 2, LocalDate.of(2030, 6, 15), DayCount.ACT_ACT_ICMA);
        assertThrows(InvalidBondException.class, () -> CouponSchedule.build(b, LocalDate.of(2030, 6, 15)));
        assertThrows(InvalidBondException.class, () -> CouponSchedule.build(b, LocalDate.of(2031, 1, 1)));
        assertThrows(InvalidBondException.class, () -> CouponSchedule.build(b, null));
    }

    @Test
    void excessiveTermRejected() {
        BondSpec b = bond("100", "0.05", 12, LocalDate.of(2300, 1, 15), DayCount.ACT_ACT_ICMA);
        assertThrows(InvalidBondException.class, () -> CouponSchedule.build(b, LocalDate.of(2026, 1, 1)));
    }
}
