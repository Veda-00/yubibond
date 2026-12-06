package com.yubi.bond.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MarketQuoteTest {
    private static final Instant NOW = Instant.parse("2026-12-06T04:00:00Z");
    private static final Instant T = Instant.parse("2026-12-05T10:15:30Z");

    private static BigDecimal bd(String s) {
        return new BigDecimal(s);
    }

    @Test
    void validQuoteIsAcceptedAndSourceTrimmed() {
        MarketQuote q = new MarketQuote(bd("0.0652"), T, "  DESK-1:india.gsec  ");
        assertEquals(bd("0.0652"), q.yield());
        assertEquals(T, q.observedAt());
        assertEquals("DESK-1:india.gsec", q.source());
    }

    @Test
    void yieldBoundsMatchPricerConvention() {
        assertDoesNotThrow(() -> new MarketQuote(bd("10"), T, "S"));
        assertDoesNotThrow(() -> new MarketQuote(bd("-0.0099"), T, "S"));
        assertThrows(InvalidBondException.class, () -> new MarketQuote(null, T, "S"));
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("10.0001"), T, "S"));
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("-1"), T, "S"));
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("-3"), T, "S"));
    }

    @Test
    void missingTimestampRejected() {
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("0.05"), null, "S"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "has space", "semi;colon", "slash/x", "quote'x", "ünï"})
    void invalidSourceRejected(String src) {
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("0.05"), T, src));
    }

    @Test
    void nullAndOverlongSourceRejectedBoundaryAccepted() {
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("0.05"), T, null));
        assertDoesNotThrow(() -> new MarketQuote(bd("0.05"), T, "a".repeat(64)));
        assertThrows(InvalidBondException.class, () -> new MarketQuote(bd("0.05"), T, "a".repeat(65)));
    }

    @Test
    void futureQuoteRejectedBeyondClockSkewOnly() {
        MarketQuote withinSkew = new MarketQuote(bd("0.05"), NOW.plus(Duration.ofMinutes(4)), "S");
        assertSame(withinSkew, withinSkew.requireNotFuture(NOW));
        MarketQuote future = new MarketQuote(bd("0.05"), NOW.plus(Duration.ofMinutes(6)), "S");
        assertThrows(InvalidBondException.class, () -> future.requireNotFuture(NOW));
    }

    @Test
    void stalenessCheck() {
        MarketQuote q = new MarketQuote(bd("0.05"), NOW.minus(Duration.ofHours(2)), "S");
        assertDoesNotThrow(() -> q.requireNotOlderThan(NOW, Duration.ofHours(3)));
        assertThrows(InvalidBondException.class, () -> q.requireNotOlderThan(NOW, Duration.ofHours(1)));
        assertThrows(InvalidBondException.class, () -> q.requireNotOlderThan(NOW, Duration.ZERO));
        assertThrows(InvalidBondException.class, () -> q.requireNotOlderThan(NOW, Duration.ofHours(-1)));
        assertThrows(InvalidBondException.class, () -> q.requireNotOlderThan(NOW, null));
    }

    @Test
    void resolveYieldRequiresExactlyOneSource() {
        MarketQuote q = new MarketQuote(bd("0.061"), T, "S");
        assertEquals(bd("0.061"), MarketQuote.resolveYield(null, q, NOW));
        assertEquals(bd("0.05"), MarketQuote.resolveYield(bd("0.05"), null, NOW));
        assertThrows(InvalidBondException.class, () -> MarketQuote.resolveYield(bd("0.05"), q, NOW));
        assertThrows(InvalidBondException.class, () -> MarketQuote.resolveYield(null, null, NOW));
    }

    @Test
    void resolveYieldValidatesExplicitYieldAndRejectsFutureQuote() {
        assertThrows(InvalidBondException.class, () -> MarketQuote.resolveYield(bd("11"), null, NOW));
        MarketQuote future = new MarketQuote(bd("0.05"), NOW.plus(Duration.ofDays(1)), "S");
        assertThrows(InvalidBondException.class, () -> MarketQuote.resolveYield(null, future, NOW));
    }

    @Test
    void quotedYieldDrivesPricerIdenticallyToExplicitYield() {
        BondSpec b = new BondSpec(bd("100"), bd("0.0575"), 2, java.time.LocalDate.of(2017, 11, 15),
                DayCount.THIRTY_360_BOND_BASIS);
        MarketQuote q = new MarketQuote(bd("0.065"), T, "S");
        BondPricer p = new BondPricer();
        java.time.LocalDate s = java.time.LocalDate.of(2008, 2, 15);
        assertEquals(p.value(b, s, bd("0.065")), p.value(b, s, MarketQuote.resolveYield(null, q, NOW)));
    }
}
