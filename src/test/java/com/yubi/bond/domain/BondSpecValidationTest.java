package com.yubi.bond.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BondSpecValidationTest {
    private static final LocalDate M = LocalDate.of(2030, 1, 1);
    private static final DayCount DC = DayCount.ACT_ACT_ICMA;

    @Test
    void validSpecAcceptedIncludingZeroAndFullCoupon() {
        assertDoesNotThrow(() -> new BondSpec(new BigDecimal("100"), new BigDecimal("0.05"), 2, M, DC));
        assertTrue(new BondSpec(new BigDecimal("100"), BigDecimal.ZERO, 1, M, DC).isZeroCoupon());
        assertDoesNotThrow(() -> new BondSpec(new BigDecimal("0.01"), BigDecimal.ONE, 12, M, DC));
    }

    @Test
    void invalidFaceValueRejected() {
        assertThrows(InvalidBondException.class, () -> new BondSpec(null, new BigDecimal("0.05"), 2, M, DC));
        assertThrows(InvalidBondException.class, () -> new BondSpec(BigDecimal.ZERO, new BigDecimal("0.05"), 2, M, DC));
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("-1"), new BigDecimal("0.05"), 2, M, DC));
    }

    @Test
    void invalidCouponRateRejected() {
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), null, 2, M, DC));
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), new BigDecimal("-0.01"), 2, M, DC));
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), new BigDecimal("1.01"), 2, M, DC));
        // a percentage typed as 5 instead of 0.05 must be rejected, not silently priced
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), new BigDecimal("5"), 2, M, DC));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, 3, 5, 6, 7, 24, 365})
    void unsupportedFrequenciesRejected(int f) {
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), new BigDecimal("0.05"), f, M, DC));
    }

    @Test
    void missingMaturityOrDayCountRejected() {
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), new BigDecimal("0.05"), 2, null, DC));
        assertThrows(InvalidBondException.class, () -> new BondSpec(new BigDecimal("100"), new BigDecimal("0.05"), 2, M, null));
    }
}
