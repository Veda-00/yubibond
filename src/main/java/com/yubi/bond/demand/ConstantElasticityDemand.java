package com.yubi.bond.demand;

import com.yubi.bond.domain.BigMath;
import com.yubi.bond.domain.InvalidBondException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Constant-elasticity demand: {@code Q(P) = Q0 * (P / P0)^(-epsilon)}.
 *
 * <h2>Scope and assumptions</h2>
 * <ul>
 *   <li>This is a stand-alone demand-side analytics module. It is NOT connected to yield, duration, convexity or
 *       the yield-sensitivity feature; the caller supplies prices. Nothing here prices a bond.</li>
 *   <li>{@code epsilon} is the (positive) price elasticity of demand; the demand curve is downward sloping.
 *       Elasticity is the same at every price (that is what "constant elasticity" means), but the model is only a
 *       local/empirical approximation, and extrapolating far from the observed (P0, Q0) is the caller's risk.</li>
 *   <li>Static, single-period, single-good model: no supply side, no cross-price effects, no capacity limit.</li>
 *   <li>Revenue = P * Q(P). Revenue falls as price rises when epsilon &gt; 1, is constant when epsilon = 1 and
 *       rises when epsilon &lt; 1.</li>
 *   <li>Input limits (rejected, never clamped): Q0 &gt; 0, P0 &gt; 0, 0 &lt; epsilon &le; 20, price &gt; 0 and the
 *       price ratio P/P0 within [1e-6, 1e6].</li>
 *   <li>Arithmetic: BigDecimal, 40 significant digits (HALF_EVEN) using the project's own ln/exp series; reported
 *       values are rounded HALF_UP to 8 dp.</li>
 * </ul>
 */
public record ConstantElasticityDemand(BigDecimal q0, BigDecimal p0, BigDecimal epsilon) {

    public static final BigDecimal MAX_EPSILON = BigDecimal.valueOf(20);
    public static final BigDecimal MIN_RATIO = new BigDecimal("1e-6");
    public static final BigDecimal MAX_RATIO = new BigDecimal("1e6");
    public static final int MAX_CURVE_POINTS = 200;

    private static final MathContext MC = new MathContext(40, RoundingMode.HALF_EVEN);
    private static final int SCALE = 8;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /** How revenue P*Q responds to a price increase. */
    public enum RevenueResponse { INCREASES_WITH_PRICE, CONSTANT, DECREASES_WITH_PRICE }

    public ConstantElasticityDemand {
        if (q0 == null || q0.signum() <= 0) {
            throw new InvalidBondException("q0 (reference quantity) must be > 0");
        }
        if (p0 == null || p0.signum() <= 0) {
            throw new InvalidBondException("p0 (reference price) must be > 0");
        }
        if (epsilon == null || epsilon.signum() <= 0 || epsilon.compareTo(MAX_EPSILON) > 0) {
            throw new InvalidBondException("epsilon (price elasticity) must be in (0, 20]");
        }
    }

    public RevenueResponse revenueResponse() {
        int c = epsilon.compareTo(BigDecimal.ONE);
        return c > 0 ? RevenueResponse.DECREASES_WITH_PRICE
                : c == 0 ? RevenueResponse.CONSTANT : RevenueResponse.INCREASES_WITH_PRICE;
    }

    /** Quantity demanded at {@code price}. */
    public BigDecimal quantity(BigDecimal price) {
        return round(rawQuantity(price));
    }

    /** Revenue P * Q(P) at {@code price}. */
    public BigDecimal revenue(BigDecimal price) {
        return round(price.multiply(rawQuantity(price), MC));
    }

    /** Quantity, revenue and percentage changes versus (P0, Q0) at {@code price}. */
    public DemandPoint at(BigDecimal price) {
        BigDecimal q = rawQuantity(price);
        BigDecimal rev = price.multiply(q, MC);
        BigDecimal baseRev = p0.multiply(q0, MC);
        return new DemandPoint(price, round(q), round(rev),
                round(q.divide(q0, MC).subtract(BigDecimal.ONE, MC).multiply(HUNDRED, MC)),
                round(rev.divide(baseRev, MC).subtract(BigDecimal.ONE, MC).multiply(HUNDRED, MC)));
    }

    /** Demand points for a list of prices (1 to {@value #MAX_CURVE_POINTS}). */
    public List<DemandPoint> curve(List<BigDecimal> prices) {
        if (prices == null || prices.isEmpty()) {
            throw new InvalidBondException("prices must contain at least one value");
        }
        if (prices.size() > MAX_CURVE_POINTS) {
            throw new InvalidBondException("at most " + MAX_CURVE_POINTS + " prices are supported");
        }
        List<DemandPoint> out = new ArrayList<>(prices.size());
        for (BigDecimal p : prices) {
            out.add(at(p));
        }
        return List.copyOf(out);
    }

    /** Inverse demand: the price at which quantity {@code q} is demanded, P = P0 * (Q/Q0)^(-1/epsilon). */
    public BigDecimal priceForQuantity(BigDecimal q) {
        if (q == null || q.signum() <= 0) {
            throw new InvalidBondException("quantity must be > 0");
        }
        BigDecimal ratio = q.divide(q0, MC);
        BigDecimal exponent = BigDecimal.ONE.divide(epsilon, MC).negate();
        BigDecimal price = p0.multiply(BigMath.pow(ratio, exponent, MC), MC);
        checkRatio(price.divide(p0, MC));
        return round(price);
    }

    private BigDecimal rawQuantity(BigDecimal price) {
        if (price == null || price.signum() <= 0) {
            throw new InvalidBondException("price must be > 0");
        }
        BigDecimal ratio = price.divide(p0, MC);
        checkRatio(ratio);
        return q0.multiply(BigMath.pow(ratio, epsilon.negate(), MC), MC);
    }

    private static void checkRatio(BigDecimal ratio) {
        if (ratio.compareTo(MIN_RATIO) < 0 || ratio.compareTo(MAX_RATIO) > 0) {
            throw new InvalidBondException("price / p0 must be within [1e-6, 1e6]");
        }
    }

    private static BigDecimal round(BigDecimal x) {
        return x.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
