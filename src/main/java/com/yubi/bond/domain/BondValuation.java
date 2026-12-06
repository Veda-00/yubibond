package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Full valuation result. Amounts are for the bond's face value, rounded HALF_UP to 8 dp;
 * cleanPrice is derived as dirtyPrice - accruedInterest so that clean + accrued == dirty EXACTLY.
 */
public record BondValuation(
        LocalDate settlementDate,
        BigDecimal yield,
        LocalDate previousCouponDate,
        LocalDate nextCouponDate,
        BigDecimal dirtyPrice,
        BigDecimal accruedInterest,
        BigDecimal cleanPrice,
        BigDecimal cleanPricePer100,
        BigDecimal dirtyPricePer100,
        BigDecimal macaulayDuration,
        BigDecimal modifiedDuration,
        BigDecimal convexity,
        BigDecimal dv01,
        List<CashFlow> cashFlows) {

    /** Same valuation with the cash-flow list omitted (for compact responses). */
    public BondValuation withoutCashFlows() {
        return new BondValuation(settlementDate, yield, previousCouponDate, nextCouponDate, dirtyPrice,
                accruedInterest, cleanPrice, cleanPricePer100, dirtyPricePer100, macaulayDuration,
                modifiedDuration, convexity, dv01, List.of());
    }
}
