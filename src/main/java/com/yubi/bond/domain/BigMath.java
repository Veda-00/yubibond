package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Arbitrary-precision ln / exp (BigDecimal has no fractional powers). Pure series, no doubles. */
public final class BigMath {
    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private BigMath() {
    }

    /** Natural log, x > 0, result accurate to roughly mc.getPrecision() digits. */
    public static BigDecimal ln(BigDecimal x, MathContext mc) {
        if (x.signum() <= 0) {
            throw new ArithmeticException("ln of non-positive number");
        }
        MathContext w = new MathContext(mc.getPrecision() + 15, RoundingMode.HALF_EVEN);
        BigDecimal ln2 = lnReduced(TWO, w);
        // Scale x into [0.75, 1.5] by powers of two: x = m * 2^e
        int e = 0;
        BigDecimal m = x;
        BigDecimal hi = new BigDecimal("1.5");
        BigDecimal lo = new BigDecimal("0.75");
        while (m.compareTo(hi) > 0) {
            m = m.divide(TWO, w);
            e++;
        }
        while (m.compareTo(lo) < 0) {
            m = m.multiply(TWO, w);
            e--;
        }
        BigDecimal result = lnReduced(m, w).add(ln2.multiply(BigDecimal.valueOf(e), w), w);
        return result.round(mc);
    }

    /** ln(m) = 2 * atanh((m-1)/(m+1)) = 2 * sum z^(2n+1)/(2n+1); converges fast for m in [0.5, 2]. */
    private static BigDecimal lnReduced(BigDecimal m, MathContext w) {
        BigDecimal z = m.subtract(BigDecimal.ONE).divide(m.add(BigDecimal.ONE), w);
        BigDecimal z2 = z.multiply(z, w);
        BigDecimal term = z;
        BigDecimal sum = z;
        BigDecimal eps = BigDecimal.ONE.movePointLeft(w.getPrecision() + 2);
        for (int n = 1; n < 10_000; n++) {
            term = term.multiply(z2, w);
            BigDecimal add = term.divide(BigDecimal.valueOf(2L * n + 1), w);
            sum = sum.add(add, w);
            if (add.abs().compareTo(eps) < 0) {
                break;
            }
        }
        return sum.multiply(TWO, w);
    }

    /** e^x via argument halving + Taylor series. */
    public static BigDecimal exp(BigDecimal x, MathContext mc) {
        if (x.signum() == 0) {
            return BigDecimal.ONE;
        }
        MathContext w = new MathContext(mc.getPrecision() + 20, RoundingMode.HALF_EVEN);
        int halvings = 0;
        BigDecimal r = x;
        BigDecimal half = new BigDecimal("0.5");
        while (r.abs().compareTo(half) > 0) {
            r = r.divide(TWO, w);
            halvings++;
        }
        BigDecimal term = BigDecimal.ONE;
        BigDecimal sum = BigDecimal.ONE;
        BigDecimal eps = BigDecimal.ONE.movePointLeft(w.getPrecision() + 2);
        for (int n = 1; n < 10_000; n++) {
            term = term.multiply(r, w).divide(BigDecimal.valueOf(n), w);
            sum = sum.add(term, w);
            if (term.abs().compareTo(eps) < 0) {
                break;
            }
        }
        for (int i = 0; i < halvings; i++) {
            sum = sum.multiply(sum, w);
        }
        return sum.round(mc);
    }

    /** base^exponent for base > 0 and arbitrary (fractional) exponent. */
    public static BigDecimal pow(BigDecimal base, BigDecimal exponent, MathContext mc) {
        return exp(ln(base, mc).multiply(exponent, mc), mc);
    }
}
