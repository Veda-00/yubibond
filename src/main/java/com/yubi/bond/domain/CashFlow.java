package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One future payment. {@code principal} is non-zero only on the final cash flow (exactly once). */
public record CashFlow(int period, LocalDate date, BigDecimal coupon, BigDecimal principal, BigDecimal total) {
}
