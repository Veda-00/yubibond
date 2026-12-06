# Problem 1: High-Precision Bond Pricing Engine

## 1. Problem Definition

Build a high-precision fixed-rate bullet bond pricing engine supporting coupon and zero-coupon bonds. It calculates coupon cash flows, accrued interest, clean and dirty prices, Macaulay and modified duration, convexity, DV01, and yield sensitivity. A separate constant-elasticity demand module implements Q(P) = Q0 × (P/P0)^(-ε); it is independent of yield sensitivity.

Candidate: Veda Sri Konduru
Institution: VIT-AP University
Roll Number: 23BCE7138
GitHub Repository: https://github.com/Veda-00/yubibond
Submission Commit SHA: [PROVIDE THE FINAL COMMIT SHA IN THE SUBMISSION FORM]

## 2. Solution Approach with usecase

A bond analyst submits bond terms, settlement date, and yield or a validated market quote. The engine returns a reproducible valuation and supporting cash flows through REST endpoints or the Java API. No external market-data service is required.

The pricing core uses BigDecimal arithmetic. Coupon dates are anchored backwards from maturity to avoid month-end date drift. Cash flows are discounted using nominal annual yield compounded at the coupon frequency.

## 3. User Interface Design wherever applicable

No separate graphical frontend is included. The application exposes REST APIs and provides interactive API documentation through Swagger UI at /swagger-ui/index.html. Users can submit JSON requests and inspect pricing, sensitivity, and sample responses.

## 4. System Architecture & Technical Approach

Implemented using Java 21, Spring Boot 3.5.7, and Maven. The domain layer contains BondSpec, CouponSchedule, DayCount, BondPricer, BigMath, MarketQuote, and valuation models. The demand module is separate from the bond-pricing domain. The API layer contains REST controllers, request/response DTOs, and exception handling.

BigMath implements logarithm and exponential calculations needed for fractional powers with BigDecimal. Supported day-count conventions are ACT/ACT ICMA, 30/360 Bond Basis, and 30E/360.

## 5. Invariants, Concurrency & Edge Conditions

Key invariants include clean price + accrued interest = dirty price, principal repayment exactly once, exclusion of cash flows on or before settlement, decreasing price as yield increases, and consistency of duration, convexity, and DV01 with finite-difference checks.

Edge cases are validated, including invalid bond inputs, unsupported day-count conventions, and zero-coupon bonds. The application uses request-based calculations; dedicated high-concurrency load testing has not been performed.

The Excel PRICE reference example was independently reproduced: 94.63436162.

Verification on Windows:
- `mvn clean test`: 109 tests passed across 8 test classes; zero failures, errors, or skipped tests.
- Docker image built successfully.
- Container started successfully, and GET /api/v1/bonds/sample returned HTTP 200.
- Pricing and sensitivity REST endpoints were manually exercised successfully.

## 6. Empirical Benchmarks & Performance Metrics

An ad-hoc benchmark in tests/PerfSmoke.java measured 20,000 valuations of a 10-year semi-annual bond at approximately 138 microseconds per valuation, including analytics. Two runs took 2754 ms and 2755 ms. This is an indicative smoke benchmark, not a statistically rigorous JMH benchmark.

## 7. Trade-Off Analysis & Scalability Limits

The engine prioritizes deterministic decimal arithmetic and a testable, framework-independent pricing core. Supported day counts are limited to ACT/ACT ICMA, 30/360 Bond Basis, and 30E/360. ACT/360 and ACT/365F are rejected. ACT/ACT ICMA assumes regular coupon periods; stub periods are unsupported.

Business-day adjustments, ex-coupon periods, yield solving, and issue-date schedules are not implemented. The demand model is a static single-good model with elasticity ε in (0, 20], and is library-only. High-volume concurrency and production-scale performance require further benchmarking.

## 8. AI Assistance Audit Log (Mandatory)

Claude Code was used during implementation and debugging; ChatGPT was also used for review and development guidance. AI-generated code and suggestions were reviewed and tested.

Examples of issues identified and corrected:
1. A convexity test used rounded prices at 8 decimal places; dividing the second difference by a small squared yield step amplified rounding error. The test was corrected using a larger face value.
2. A DV01 test used a one-sided price difference. It was corrected to use a central difference.
3. A manually calculated expected price was incorrect (973.26). Independent Python Decimal calculation gave 973.2698805, and the test expectation was corrected.
4. The REST test class initially used an `*IT` name that Maven Surefire did not discover by default. It was renamed to `*IntegrationTest`, and test execution was verified.
5. Shell brace-expansion and greedy sed issues were caught during development and corrected.

The candidate reviewed the implementation, corrected defects, and verified the final tests and Docker execution.
