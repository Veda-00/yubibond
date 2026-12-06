# Bond Pricing Engine (Yubi Engineering Campus Challenge — Problem 1)

High-precision bullet-bond pricing in **Java 21 / Spring Boot 3.5 / Maven**, using `BigDecimal` end to end
(no `double` in the pricing path), `java.time` for dates, JUnit 5 tests, REST API with Swagger UI, Docker.

## One-command execution

Requires JDK 21 + Maven 3.9+, **or** Docker. (A Maven Wrapper is not included: it could not be generated in the
authoring environment, which had no access to Maven Central. Create one with `mvn wrapper:wrapper -Dmaven=3.9.9`.)

```bash
./run.sh            # clean test + package, then prints sample valuations
./run.sh serve      # same, then starts the REST API  ->  http://localhost:8080/swagger-ui/index.html
```

### Windows PowerShell

Run the application in demo mode:

```powershell
mvn -B -q clean package
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }
java -jar target\bond-engine.jar --demo
```

Start the REST API:

```powershell
mvn -B -q clean package
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }
java -jar target\bond-engine.jar
```

Open Swagger UI at `http://localhost:8080/swagger-ui/index.html`.

Docker:

```bash
docker build -t yubi-bond . && docker run --rm yubi-bond --demo           # sample valuations
docker run --rm -p 8080:8080 yubi-bond                                    # REST API + Swagger UI
```

Smoke test a running server: `tests/smoke.sh`. Only the first build downloads dependencies; budget a few minutes
on a cold Maven cache.

## What it computes

For a bullet bond (face, annual coupon rate, frequency 1/2/4/12, maturity, day count) settled on a date at a yield:
cash-flow schedule (only flows **after** settlement), accrued interest, **dirty price**, **clean price**
(= dirty − accrued, exact), clean/dirty per 100, Macaulay & modified duration, convexity, DV01, and
yield-sensitivity (full reprice vs duration/convexity estimate). Zero-coupon bonds = coupon rate 0.

## Financial conventions (explicit)

* **Yield**: nominal annual rate, compounded at the coupon frequency *f* (Excel `PRICE` / street convention).
  Decimal fractions everywhere (`0.05` = 5%). Allowed range (−1, 10]. Coupon rate range [0, 1].
* **Schedule**: dates anchored on maturity, generated as `maturity − k·(12/f) months` (never iteratively), so month-end
  and leap-day handling cannot drift (e.g. maturity 31-Aug → 28/29-Feb → 31-Aug). No stubs, no business-day roll.
* **Accrual fraction** `a = DC(prevCpn, settle) / DC(prevCpn, nextCpn)`, same convention top and bottom ⇒ `0 ≤ a < 1`
  and accrued = exactly one coupon at the next coupon date. `w = 1 − a`.
* **Discounting**: cash flow *j* (0-based) discounted by `(1 + y/f)^−(w + j)`. A coupon dated **on** the settlement date
  is treated as already paid (excluded; accrued = 0). Principal repaid once, with the final coupon.
* **Day counts supported** (only these three): `ACT_ACT_ICMA`, `THIRTY_360_BOND_BASIS` (ISDA 4.16(f), no Feb-EOM rule),
  `THIRTY_E_360`. **Rejected (HTTP 400)**: `ACT/365F`, `ACT/360` and anything else — their period fraction is not defined
  by the coupon period.
* **Regular periods only / no stubs**: `ACT_ACT_ICMA` here means actual days over the actual length of a *regular* coupon
  period. Stub periods (short/long first or last coupon) and ICMA quasi-coupon dates are **not supported** for any
  convention. The engine builds a regular schedule backwards from maturity and cannot detect that a real bond has a stub,
  so such bonds would be mispriced: submit only regular-schedule bonds.
* **Precision**: 40 significant digits internally (HALF_EVEN), own `ln`/`exp` series for fractional powers. Reported amounts
  8 dp HALF_UP; per-100 prices 6 dp. Clean is derived from rounded dirty − rounded accrued so the identity is exact.

## REST API (Swagger UI: `/swagger-ui.html`, OpenAPI JSON: `/v3/api-docs`)

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/v1/bonds/price` | valuation, analytics, cash flows |
| POST | `/api/v1/bonds/sensitivity` | parallel yield-shift repricing |
| GET | `/api/v1/bonds/sample` | sample request body |

**Yield input.** Supply exactly one of `yield` or `marketQuote` (`{"yield", "observedAt", "source"}`; see
`samples/market-quote-request.json`). A quote is validated (yield in (−1, 10], ISO-8601 UTC timestamp not more than 5 min in the
future, source of 1–64 chars from `[A-Za-z0-9._:-]`). It is an input model only — **no external market-data API is called**.

Sample inputs: `samples/*.json`. Real output of the sample bonds (produced by `--demo`): `samples/sample-output.txt`.
Invalid input returns `400` with an RFC 7807 problem body.

```bash
curl -s -X POST localhost:8080/api/v1/bonds/price -H 'Content-Type: application/json' -d @samples/price-request.json
```

The reference bond (5.75%, semi-annual, 30/360, 15-Feb-2008 → 15-Nov-2017, yield 6.5%) gives clean **94.63436162**, matching
the published Excel `PRICE` example (94.63436162).

## Constant-elasticity demand module (separate from yield sensitivity)

`com.yubi.bond.demand.ConstantElasticityDemand` implements `Q(P) = Q0 · (P/P0)^(−ε)` with quantity, revenue, % changes vs
(P0, Q0), a price curve and the inverse demand price. Library-level only (no REST endpoint), not linked to yield, duration or
bond pricing. Assumptions: static single-good model, ε in (0, 20], Q0 > 0, P0 > 0, price > 0 with P/P0 in [1e-6, 1e6]
(violations are rejected, never clamped), BigDecimal arithmetic at 40 digits, outputs 8 dp HALF_UP. Revenue falls with price
when ε > 1, is constant at ε = 1, rises when ε < 1.

## Project layout

```
pom.xml  Dockerfile  run.sh  README.md  SUBMISSION.md
src/main/java/com/yubi/bond/domain   pricing core + MarketQuote (pure Java, no Spring)
src/main/java/com/yubi/bond/demand   constant-elasticity demand module (pure Java)
src/main/java/com/yubi/bond/api      REST controller, DTOs, error handling
src/test/java                        JUnit 5 unit + MockMvc integration tests
tests/                               smoke script, ad-hoc timing harness
samples/                             sample requests and real demo output
```

## Tests

Run all automated tests:

```bash
mvn clean test
```

Maven Surefire discovers all 8 test classes and executes 109 tests:
- 96 domain and demand unit tests.
- 13 Spring REST integration tests using MockMvc.

Coverage includes pricing, zero-coupon bonds, coupon frequencies, date boundaries, day counts, rounding, invariants, duration and convexity, sensitivity, market-quote validation, demand calculations, API responses, error handling, and OpenAPI documentation.

## Verification status

The following checks were performed on Windows with Java 21 and Maven:

| Item | Status |
|---|---|
| `mvn clean test` | Executed successfully: 109 passed, 0 failures, 0 errors, 0 skipped |
| Domain and demand tests | 96 passed |
| Spring REST integration tests | 13 passed |
| Sample pricing endpoint | Manually verified successfully |
| Sensitivity endpoint | Manually verified successfully |
| Docker image build | Successful |
| Docker container startup | Successful |
| Docker `GET /api/v1/bonds/sample` | HTTP 200 |
| JMH benchmark | Not performed |
| Ad-hoc performance smoke test | Approximately 138 microseconds per valuation; not statistically rigorous |

The Docker container was started and its sample endpoint was checked over HTTP. The Docker `--demo` mode has not been separately verified.