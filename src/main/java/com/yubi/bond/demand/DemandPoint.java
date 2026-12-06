package com.yubi.bond.demand;

import java.math.BigDecimal;

/** Demand at one price. Changes are percentages relative to the reference point (P0, Q0). 8 dp, HALF_UP. */
public record DemandPoint(BigDecimal price, BigDecimal quantity, BigDecimal revenue,
                          BigDecimal quantityChangePct, BigDecimal revenueChangePct) {
}
