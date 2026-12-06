# tests/

Automated unit and integration tests live in the conventional Maven location, `src/test/java`
(run with `mvn clean test`):

| Class | Scope |
|---|---|
| `domain/BondPricerTest` | pricing, accrued, clean/dirty, zero-coupon, frequencies, leap years, month-end, boundaries, rounding, duration/convexity, sensitivity |
| `domain/CouponScheduleTest` | schedule generation, month-end/leap-day anchoring, settlement-on-coupon, term cap |
| `domain/DayCountTest` | 30/360 bond basis, 30E/360, ACT/ACT, rejection of unsupported conventions |
| `domain/BondSpecValidationTest` | invalid input rejection |
| `domain/BigMathTest` | ln / exp / fractional power accuracy |
| `domain/MarketQuoteTest` | market quote validation, future/stale checks, yield-source resolution |
| `demand/ConstantElasticityDemandTest` | constant-elasticity demand formula, revenue behaviour, inverse, validation |
| `api/BondControllerIntegrationTest` | REST integration tests (MockMvc), incl. 400 handling and OpenAPI doc |

This folder holds:

* `domain-test-run.txt` — log of the executed domain/demand test run.
* `smoke.sh` — curl-based smoke test against a running server.
* `PerfSmoke.java` — ad-hoc timing harness (NOT JMH): `java -cp target/classes tests/PerfSmoke.java`.
