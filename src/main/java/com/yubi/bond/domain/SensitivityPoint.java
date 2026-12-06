package com.yubi.bond.domain;

import java.math.BigDecimal;

/** Full reprice at a shifted yield, plus the duration/convexity approximation for comparison. */
public record SensitivityPoint(int shiftBps, BigDecimal yield, BigDecimal cleanPrice, BigDecimal dirtyPrice,
                               BigDecimal dirtyChangePct, BigDecimal approxDirtyChangePct) {
}
