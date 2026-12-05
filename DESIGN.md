# LedgeX — Design & Architecture

All domain concepts in this document use the canonical terms defined in [`UBIQUITOUS_LANGUAGE.md`](./UBIQUITOUS_LANGUAGE.md).

---

## Five Rules Enforced by LedgeX

1. **Unique Email per User:** Two Users cannot register with the same email address; duplicate registration throws a `BadRequestException` ([`UserService.java:33-35`](ledgex_backend/src/main/java/com/ledgex/auth/service/UserService.java#L33-L35)).
2. **One Budget per Category per Month:** A User cannot create more than one Budget for the same category, month, and year, enforced by both a database unique constraint and a service check ([`Budget.java:28-30`](ledgex_backend/src/main/java/com/ledgex/budget/entity/Budget.java#L28-L30), [`BudgetService.java:124-132`](ledgex_backend/src/main/java/com/ledgex/budget/service/BudgetService.java#L124-L132)).
3. **Positive Monetary Amounts:** Every Transaction amount, Budget Monthly Limit, Savings Goal target amount, and Contribution must be strictly greater than zero (`>= 0.01`) ([`TransactionRequest.java:30`](ledgex_backend/src/main/java/com/ledgex/transaction/dto/TransactionRequest.java#L30), [`BudgetRequest.java:27`](ledgex_backend/src/main/java/com/ledgex/budget/dto/BudgetRequest.java#L27), [`SavingsGoalRequest.java:28`](ledgex_backend/src/main/java/com/ledgex/savings/dto/SavingsGoalRequest.java#L28), [`ContributionRequest.java:19`](ledgex_backend/src/main/java/com/ledgex/savings/dto/ContributionRequest.java#L19)).
4. **Blocked Contributions on Cancelled Goals & Auto-Completion:** A User cannot make a Contribution to a `CANCELLED` Savings Goal; when a Contribution brings `savedAmount >= targetAmount`, the Savings Goal Status automatically transitions to `COMPLETED` ([`SavingsGoalService.java:120-131`](ledgex_backend/src/main/java/com/ledgex/savings/service/SavingsGoalService.java#L120-L131)).
5. **Strict User Data Isolation:** Every Transaction, Budget, Savings Goal, Subscription, Analytics calculation, and AI Financial Coach prompt is scoped strictly to the authenticated `User` resolved from the JWT token ([`SecurityConfig.java:54-64`](ledgex_backend/src/main/java/com/ledgex/config/SecurityConfig.java#L54-L64), [`TransactionService.java:93-95`](ledgex_backend/src/main/java/com/ledgex/transaction/service/TransactionService.java#L93-L95)).

---

## Three Design Decisions

### 1. Stateless JWT Security Filter Chain
- **Principle Applied:** Single Responsibility Principle (SRP) & Security Boundary Separation
- **Where it lives:** [`SecurityConfig.java:50-67`](ledgex_backend/src/main/java/com/ledgex/config/SecurityConfig.java#L50-L67)
- **Before & Why Changed:** Without a centralized stateless filter chain, controllers would need to manually extract and validate tokens or rely on server-side `HttpSession` state. Moving authentication into `JwtAuthenticationFilter` + `SessionCreationPolicy.STATELESS` keeps controllers focused purely on HTTP routing while allowing the backend to scale statelessly on Railway.

### 2. Exact `BigDecimal` Arithmetic for All Financial Values
- **Principle Applied:** Domain Integrity / Correctness
- **Where it lives:** [`Transaction.java:38-39`](ledgex_backend/src/main/java/com/ledgex/transaction/entity/Transaction.java#L38-L39), [`AnalyticsService.java:120-123`](ledgex_backend/src/main/java/com/ledgex/analytics/service/AnalyticsService.java#L120-L123)
- **Before & Why Changed:** Using `double` or `float` for money introduces binary floating-point rounding drift across sums and percentages. Replacing floating-point types with `BigDecimal` (`DECIMAL(15,2)`) and explicit `RoundingMode.HALF_UP` guarantees exact currency calculations across Transactions, Budgets, Savings Goals, and the Financial Health Score.

### 3. External LLM Isolation with Deterministic Fallback
- **Principle Applied:** Dependency Inversion / Boundary Isolation
- **Where it lives:** [`GeminiService.java:91-97`](ledgex_backend/src/main/java/com/ledgex/ai/gemini/service/GeminiService.java#L91-L97), [`GeminiService.java:471-558`](ledgex_backend/src/main/java/com/ledgex/ai/gemini/service/GeminiService.java#L471-L558)
- **Before & Why Changed:** Calling the Google Gemini API directly without a fallback caused the AI Insights view to fail with 500 errors whenever the API key was missing, rate-limited, or offline. Wrapping the external HTTP `RestClient` call inside `GeminiService` with `buildFallbackResponse()` ensures the User still receives structured advice derived from deterministic `AIInsightsService` and `AnalyticsService` metrics.

---

## One System Boundary

- **Where core logic stops and the outside world begins:** [`GeminiService.java:284-322`](ledgex_backend/src/main/java/com/ledgex/ai/gemini/service/GeminiService.java#L284-L322) and [`GeminiService.java:408-449`](ledgex_backend/src/main/java/com/ledgex/ai/gemini/service/GeminiService.java#L408-L449), where Spring `RestClient` sends HTTPS requests to the external Google Gemini REST API.
- **Which dependency it protects from:** It protects LedgeX's core domain services (`AnalyticsService`, `AIInsightsService`, `BudgetService`, `SavingsGoalService`) from external network failures, third-party API rate limits, unconfigured API keys, and malformed LLM responses (enforced via `RESPONSE_SCHEMA` at [`GeminiService.java:49-61`](ledgex_backend/src/main/java/com/ledgex/ai/gemini/service/GeminiService.java#L49-L61)).

---

## AI Use

- **Tools Used & For What:** Used AI assistants (Google Gemini / Antigravity) to scaffold Spring Boot DTOs and React page components, generate the 6-month realistic demo dataset in [`generate_nishka_demo_data.sql`](generate_nishka_demo_data.sql), and draft initial documentation.
- **One AI Suggestion Rejected & Why:** AI suggested passing raw Transaction lists directly to Gemini and letting the LLM calculate monthly totals and the Financial Health Score inside the prompt. We rejected this because LLMs hallucinate arithmetic; instead, [`AnalyticsService.java:323-381`](ledgex_backend/src/main/java/com/ledgex/analytics/service/AnalyticsService.java#L323-L381) computes the 0–100 score and all `BigDecimal` totals deterministically in Java, and only verified aggregates are injected into the AI Financial Coach prompt.
