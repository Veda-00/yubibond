package com.yubi.bond.domain;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

/**
 * A validated market yield observation: the yield, when it was observed, and where it came from.
 * This is an input model only; no external market-data API is called anywhere in this project.
 *
 * <p>Assumptions: {@code yield} uses the same convention as the pricer (nominal annual, compounded at the coupon
 * frequency, decimal fraction in (-1, 10]); {@code observedAt} is an absolute UTC instant; {@code source} is an
 * opaque identifier of 1-64 characters from [A-Za-z0-9._:-] (it is recorded, never interpreted).
 * Timestamp checks that need "now" are explicit methods taking the reference instant, so they are testable.
 */
public record MarketQuote(BigDecimal yield, Instant observedAt, String source) {

    /** Tolerated clock skew when rejecting quotes observed "in the future". */
    public static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    private static final Pattern SOURCE_PATTERN = Pattern.compile("[A-Za-z0-9._:-]{1,64}");

    public MarketQuote {
        BondPricer.validateYield(yield);
        if (observedAt == null) {
            throw new InvalidBondException("marketQuote.observedAt is required (ISO-8601 UTC, e.g. 2026-12-05T10:15:30Z)");
        }
        if (source == null || source.isBlank()) {
            throw new InvalidBondException("marketQuote.source is required");
        }
        source = source.trim();
        if (!SOURCE_PATTERN.matcher(source).matches()) {
            throw new InvalidBondException("marketQuote.source must be 1-64 characters from [A-Za-z0-9._:-]");
        }
    }

    /** Rejects quotes observed after {@code now} (beyond {@link #MAX_CLOCK_SKEW}). */
    public MarketQuote requireNotFuture(Instant now) {
        if (observedAt.isAfter(now.plus(MAX_CLOCK_SKEW))) {
            throw new InvalidBondException("marketQuote.observedAt (" + observedAt + ") is in the future");
        }
        return this;
    }

    /** Rejects quotes older than {@code maxAge} relative to {@code now}. */
    public MarketQuote requireNotOlderThan(Instant now, Duration maxAge) {
        if (maxAge == null || maxAge.isNegative() || maxAge.isZero()) {
            throw new InvalidBondException("maxAge must be a positive duration");
        }
        if (observedAt.isBefore(now.minus(maxAge))) {
            throw new InvalidBondException("marketQuote from '" + source + "' is stale: observed " + observedAt
                    + ", older than " + maxAge);
        }
        return this;
    }

    /**
     * Resolves the yield for a pricing request: exactly one of an explicit yield or a market quote must be given.
     * A quote is validated and must not be dated in the future relative to {@code now}.
     */
    public static BigDecimal resolveYield(BigDecimal explicitYield, MarketQuote quote, Instant now) {
        if (explicitYield != null && quote != null) {
            throw new InvalidBondException("provide exactly one of 'yield' or 'marketQuote', not both");
        }
        if (explicitYield == null && quote == null) {
            throw new InvalidBondException("one of 'yield' or 'marketQuote' is required");
        }
        if (quote != null) {
            return quote.requireNotFuture(now).yield();
        }
        BondPricer.validateYield(explicitYield);
        return explicitYield;
    }
}
