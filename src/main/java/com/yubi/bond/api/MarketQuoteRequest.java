package com.yubi.bond.api;

import com.yubi.bond.domain.MarketQuote;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;

/** Market yield observation. Fields are validated by {@link MarketQuote}, so errors carry a precise message. */
@Schema(description = "A market yield observation (input only; no external market-data API is called)")
public record MarketQuoteRequest(
        @Schema(example = "0.065", description = "Yield, decimal fraction in (-1, 10]") BigDecimal yield,
        @Schema(example = "2026-12-05T10:15:30Z", type = "string", format = "date-time",
                description = "Observation time (ISO-8601 UTC); future-dated quotes are rejected") Instant observedAt,
        @Schema(example = "DESK-1", description = "Source identifier, 1-64 chars of [A-Za-z0-9._:-]") String source) {

    public MarketQuote toQuote() {
        return new MarketQuote(yield, observedAt, source);
    }
}
