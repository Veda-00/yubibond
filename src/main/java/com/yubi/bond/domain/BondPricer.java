package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Bond pricing engine.
 *
 * <h2>Conventions (all stated explicitly)</h2>
 * <ul>
 *   <li>Yield is a nominal annual rate compounded at the coupon frequency f ("street"/Excel PRICE convention),
 *       as a decimal (0.05 = 5%). Per-period rate is y/f.</li>
 *   <li>Let a = DC(prevCoupon, settle) / DC(prevCoupon, nextCoupon) and w = 1 - a (fraction of the current
 *       period remaining). Cash flow j (j = 0..N-1) is discounted by (1 + y/f)^-(w + j).</li>
 *   <li>Dirty price = sum of discounted future cash flows (flows dated on/before settlement are excluded).</li>
 *   <li>Accrued interest = coupon * a. Clean = dirty - accrued. Zero-coupon: accrued = 0.</li>
 *   <li>Principal is repaid once, with the final coupon, at par.</li>
 *   <li>Internal arithmetic: BigDecimal, 40 significant digits (HALF_EVEN). Reported amounts: 8 dp HALF_UP.</li>
 * </ul>
 */
public final class BondPricer {

    static final MathContext MC = new MathContext(40, RoundingMode.HALF_EVEN);
    private static final int AMOUNT_SCALE = 8;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MAX_YIELD = BigDecimal.TEN;
    private static final BigDecimal ONE_BP = new BigDecimal("0.0001");

    /** Exact (unrounded) internals shared by pricing and analytics. */
    private record Raw(CouponSchedule schedule, BigDecimal accrualFraction, BigDecimal w, BigDecimal base,
                       BigDecimal[] couponAmt, BigDecimal[] principalAmt, BigDecimal[] pv, BigDecimal dirty,
                       BigDecimal accrued, int n) {
    }

    public BondValuation value(BondSpec spec, LocalDate settlement, BigDecimal yield) {
        Raw r = compute(spec, settlement, yield);
        int f = spec.frequency();
        BigDecimal fBD = BigDecimal.valueOf(f);

        BigDecimal macaulayNum = BigDecimal.ZERO;
        BigDecimal convexNum = BigDecimal.ZERO;
        for (int j = 0; j < r.n(); j++) {
            BigDecimal t = r.w().add(BigDecimal.valueOf(j), MC).divide(fBD, MC); // years
            macaulayNum = macaulayNum.add(r.pv()[j].multiply(t, MC), MC);
            BigDecimal tPlus = t.add(BigDecimal.ONE.divide(fBD, MC), MC);
            convexNum = convexNum.add(r.pv()[j].multiply(t, MC).multiply(tPlus, MC), MC);
        }
        BigDecimal macaulay = macaulayNum.divide(r.dirty(), MC);
        BigDecimal modified = macaulay.divide(r.base(), MC);
        BigDecimal convexity = convexNum.divide(r.dirty().multiply(r.base().multiply(r.base(), MC), MC), MC);
        BigDecimal dv01 = modified.multiply(r.dirty(), MC).multiply(ONE_BP, MC);

        BigDecimal dirty = r.dirty().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        BigDecimal accrued = r.accrued().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        BigDecimal clean = dirty.subtract(accrued);

        List<CashFlow> flows = new ArrayList<>(r.n());
        for (int j = 0; j < r.n(); j++) {
            BigDecimal c = r.couponAmt()[j].setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
            BigDecimal p = r.principalAmt()[j].setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
            flows.add(new CashFlow(j + 1, r.schedule().futureDates().get(j), c, p, c.add(p)));
        }

        return new BondValuation(settlement, yield, r.schedule().previousCoupon(), r.schedule().nextCoupon(),
                dirty, accrued, clean,
                per100(r.dirty().subtract(r.accrued(), MC), spec.faceValue()),
                per100(r.dirty(), spec.faceValue()),
                macaulay.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                modified.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                convexity.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                dv01.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                List.copyOf(flows));
    }

    /** Reprice at each parallel yield shift (basis points), alongside the duration/convexity estimate. */
    public List<SensitivityPoint> sensitivity(BondSpec spec, LocalDate settlement, BigDecimal yield,
                                              List<Integer> shiftsBps) {
        if (shiftsBps == null || shiftsBps.isEmpty()) {
            throw new InvalidBondException("shiftsBps must contain at least one value");
        }
        if (shiftsBps.size() > 200) {
            throw new InvalidBondException("at most 200 shifts are supported");
        }
        BondValuation base = value(spec, settlement, yield);
        Raw rawBase = compute(spec, settlement, yield);
        BigDecimal baseDirty = rawBase.dirty();
        List<SensitivityPoint> out = new ArrayList<>();
        for (int bps : shiftsBps) {
            BigDecimal dy = BigDecimal.valueOf(bps).multiply(ONE_BP);
            BigDecimal y2 = yield.add(dy);
            Raw shifted = compute(spec, settlement, y2);
            BigDecimal actualPct = shifted.dirty().subtract(baseDirty, MC).divide(baseDirty, MC).multiply(HUNDRED, MC);
            BigDecimal approx = base.modifiedDuration().negate().multiply(dy, MC)
                    .add(base.convexity().multiply(dy, MC).multiply(dy, MC).divide(BigDecimal.valueOf(2), MC), MC)
                    .multiply(HUNDRED, MC);
            BigDecimal dirty = shifted.dirty().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
            BigDecimal accrued = shifted.accrued().setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
            out.add(new SensitivityPoint(bps, y2, dirty.subtract(accrued), dirty,
                    actualPct.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP),
                    approx.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP)));
        }
        return List.copyOf(out);
    }

    private Raw compute(BondSpec spec, LocalDate settlement, BigDecimal yield) {
        validateYield(yield);
        CouponSchedule sch = CouponSchedule.build(spec, settlement);
        DayCount dc = spec.dayCount();
        long num = dc.days(sch.previousCoupon(), settlement);
        long den = dc.days(sch.previousCoupon(), sch.nextCoupon());
        if (den <= 0 || num < 0 || num > den) {
            throw new InvalidBondException("Inconsistent coupon period under " + dc + ": " + num + "/" + den);
        }
        BigDecimal a = BigDecimal.valueOf(num).divide(BigDecimal.valueOf(den), MC);
        BigDecimal w = BigDecimal.ONE.subtract(a, MC);
        BigDecimal f = BigDecimal.valueOf(spec.frequency());
        BigDecimal base = BigDecimal.ONE.add(yield.divide(f, MC), MC);
        BigDecimal v = BigDecimal.ONE.divide(base, MC);
        BigDecimal coupon = spec.faceValue().multiply(spec.couponRate(), MC).divide(f, MC);

        int n = sch.futureDates().size();
        BigDecimal[] cpn = new BigDecimal[n];
        BigDecimal[] prn = new BigDecimal[n];
        BigDecimal[] pv = new BigDecimal[n];
        BigDecimal df = w.compareTo(BigDecimal.ONE) == 0 ? v : BigMath.pow(base, w.negate(), MC);
        BigDecimal dirty = BigDecimal.ZERO;
        for (int j = 0; j < n; j++) {
            cpn[j] = coupon;
            prn[j] = (j == n - 1) ? spec.faceValue() : BigDecimal.ZERO;
            pv[j] = cpn[j].add(prn[j]).multiply(df, MC);
            dirty = dirty.add(pv[j], MC);
            df = df.multiply(v, MC);
        }
        BigDecimal accrued = coupon.multiply(a, MC);
        return new Raw(sch, a, w, base, cpn, prn, pv, dirty, accrued, n);
    }

    /** Yield must be a decimal fraction in (-1, 10] (e.g. 0.05 for 5%). */
    public static void validateYield(BigDecimal yield) {
        if (yield == null) {
            throw new InvalidBondException("yield is required");
        }
        if (yield.compareTo(BigDecimal.ONE.negate()) <= 0 || yield.compareTo(MAX_YIELD) > 0) {
            throw new InvalidBondException("yield must be a decimal fraction in (-1, 10] (e.g. 0.05 for 5%)");
        }
    }

    private static BigDecimal per100(BigDecimal amount, BigDecimal face) {
        return amount.multiply(HUNDRED, MC).divide(face, MC).setScale(6, RoundingMode.HALF_UP);
    }
}
