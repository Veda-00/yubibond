package com.yubi.bond.api;

import com.yubi.bond.domain.BondSpec;
import com.yubi.bond.domain.DayCount;
import com.yubi.bond.domain.MarketQuote;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Schema(description = "Bond definition plus valuation inputs. Rates are decimal fractions (0.05 = 5%).")
public record BondRequest(
        @NotNull @Schema(example = "100", description = "Face / par amount, > 0") BigDecimal faceValue,
        @NotNull @Schema(example = "0.0575", description = "Annual coupon rate in [0,1]; 0 = zero-coupon") BigDecimal couponRate,
        @NotNull @Schema(example = "2", description = "Coupon payments per year: 1, 2, 4 or 12") Integer frequency,
        @NotNull @Schema(example = "2017-11-15", type = "string", format = "date") LocalDate maturityDate,
        @NotNull @Schema(example = "2008-02-15", type = "string", format = "date") LocalDate settlementDate,
        @NotNull @Schema(example = "THIRTY_360_BOND_BASIS",
                description = "ACT_ACT_ICMA | THIRTY_360_BOND_BASIS | THIRTY_E_360") String dayCount,
        @Schema(example = "0.065", description = "Nominal annual yield compounded at coupon frequency, in (-1, 10]. "
                + "Provide exactly one of 'yield' or 'marketQuote'") BigDecimal yield,
        @Schema(description = "Alternative to 'yield': a validated market quote with timestamp and source")
        MarketQuoteRequest marketQuote,
        @Schema(example = "true", description = "Include the cash-flow schedule (default true)") Boolean includeCashFlows) {

    public BondSpec toSpec() {
        return new BondSpec(faceValue, couponRate, frequency, maturityDate, DayCount.parse(dayCount));
    }

    /** Exactly one of yield / marketQuote must be supplied; a quote is validated and must not be future-dated. */
    public BigDecimal resolveYield() {
        MarketQuote quote = marketQuote == null ? null : marketQuote.toQuote();
        return MarketQuote.resolveYield(yield, quote, Instant.now());
    }

    public boolean wantsCashFlows() {
        return includeCashFlows == null || includeCashFlows;
    }
}
