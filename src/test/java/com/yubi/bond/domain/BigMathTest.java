package com.yubi.bond.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.math.MathContext;
import org.junit.jupiter.api.Test;

class BigMathTest {
    private static final MathContext MC = new MathContext(40);

    @Test
    void lnOfOneIsZeroAndLnTwoMatchesKnownValue() {
        assertEquals(0, BigMath.ln(BigDecimal.ONE, MC).signum());
        BigDecimal ln2 = BigMath.ln(new BigDecimal("2"), MC);
        assertEquals(0, ln2.compareTo(new BigDecimal("0.6931471805599453094172321214581765680755")), ln2.toString());
    }

    @Test
    void expOfOneMatchesE() {
        BigDecimal e = BigMath.exp(BigDecimal.ONE, MC);
        assertEquals(0, e.compareTo(new BigDecimal("2.718281828459045235360287471352662497757")), e.toString());
    }

    @Test
    void expLnRoundTrip() {
        for (String s : new String[]{"0.01", "0.5", "1.0025", "1.05", "2.5", "17", "1234.5678"}) {
            BigDecimal x = new BigDecimal(s);
            BigDecimal back = BigMath.exp(BigMath.ln(x, MC), MC);
            assertTrue(back.subtract(x).abs().compareTo(new BigDecimal("1e-33")) < 0, s + " -> " + back);
        }
    }

    @Test
    void fractionalPowerAgreesWithDoubleMathAndSquares() {
        BigDecimal r = BigMath.pow(new BigDecimal("1.05"), new BigDecimal("0.5"), MC);
        assertEquals(Math.pow(1.05, 0.5), r.doubleValue(), 1e-14);
        assertTrue(r.multiply(r, MC).subtract(new BigDecimal("1.05")).abs().compareTo(new BigDecimal("1e-33")) < 0);
        BigDecimal r2 = BigMath.pow(new BigDecimal("1.0325"), new BigDecimal("-0.37"), MC);
        assertEquals(Math.pow(1.0325, -0.37), r2.doubleValue(), 1e-14);
    }

    @Test
    void rejectsNonPositiveLnArgument() {
        assertThrows(ArithmeticException.class, () -> BigMath.ln(BigDecimal.ZERO, MC));
        assertThrows(ArithmeticException.class, () -> BigMath.ln(new BigDecimal("-1"), MC));
    }
}
