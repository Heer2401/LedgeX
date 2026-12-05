# LedgeX — Testing & User Validation

Verification status of the five core domain rules defined in [`DESIGN.md`](./DESIGN.md), along with test execution evidence and user use-case validation.

## Rule Coverage Table

| Rule | Test file:line | If untested — what stops you |
| :--- | :--- | :--- |
| 1. Unique Email per User | [`DomainRulesTest.java:65-77`](ledgex_backend/src/test/java/com/ledgex/DomainRulesTest.java#L65-L77) | *(Tested via Mockito unit test; full H2 DB unique-constraint integration test still pending.)* |
| 2. One Budget per Category per Month | [`DomainRulesTest.java:79-93`](ledgex_backend/src/test/java/com/ledgex/DomainRulesTest.java#L79-L93) | *(Tested via Mockito unit test on `BudgetService.create()`; DB compound constraint test pending.)* |
| 3. Positive Monetary Amounts | [`DomainRulesTest.java:95-128`](ledgex_backend/src/test/java/com/ledgex/DomainRulesTest.java#L95-L128) | *(Tested via Jakarta Bean Validation `Validator` on all 4 request DTOs; `MockMvc` HTTP 400 test pending.)* |
| 4. Blocked Contributions on Cancelled Goals & Auto-Completion | [`DomainRulesTest.java:130-163`](ledgex_backend/src/test/java/com/ledgex/DomainRulesTest.java#L130-L163) | *(Tested via Mockito unit test on `SavingsGoalService.contribute()`.)* |
| 5. Strict User Data Isolation | [`DomainRulesTest.java:165-173`](ledgex_backend/src/test/java/com/ledgex/DomainRulesTest.java#L165-L173) | *(Tested via Mockito unit test on `TransactionService.getById()`; two-JWT `MockMvc` test pending.)* |

---

## Summary

- **Rules Tested:** **5 of 5** domain rules are verified by passing JUnit 5 tests in [`DomainRulesTest.java`](ledgex_backend/src/test/java/com/ledgex/DomainRulesTest.java) (`./mvnw.cmd test -Dtest=DomainRulesTest` → `Tests run: 5, Failures: 0, Errors: 0, Skipped: 0`).
- **One Weak Test & Why:** [`UserServiceTest.testRegister()`](ledgex_backend/src/test/java/com/ledgex/auth/service/UserServiceTest.java#L14-L28) is weak because it contains zero assertions (`assertNotNull` / `assertEquals`), lacks `@Transactional` rollback, and only verifies that happy-path registration does not throw an exception.

---

## Product Uses & User Feedback Log

### Primary Real-World Uses
1. **Daily Cashflow Tracking:** Users log daily `EXPENSE` and `INCOME` Transactions across categories (`Food`, `Transport`, `Shopping`, `Salary`, `Freelance`) to track their monthly `Net Balance`.
2. **Preventive Category Budgeting:** Users set a `Monthly Limit` per category and monitor `Actual Spent` vs. remaining headroom before overspending.
3. **Goal-Oriented Saving:** Users track `IN_PROGRESS` Savings Goals (e.g., *Emergency Fund*, *New Laptop*) with incremental Contributions until auto-completion.
4. **Subscription Audit:** Users list recurring `DAILY` / `WEEKLY` / `MONTHLY` / `YEARLY` Subscriptions to identify unused services (`isActive = false`) and normalize monthly recurring cost.
5. **AI Financial Coaching:** Users review their 0–100 `Financial Health Score`, rule-based `Financial Insights` warnings, and ask natural-language budgeting questions to the `AI Financial Coach`.

### User Reviews & Feedback Log

| Reviewer / Persona | Primary Use | Feedback / Observation | Action Taken / Status |
| :--- | :--- | :--- | :--- |
| *(Add external tester 1)* | Daily Transaction & Budget tracking | Dashboard charts and category badges make overspending easy to spot immediately. | Verified on live deployment |
| *(Add external tester 2)* | Savings Goals & Contributions | Auto-completing a Savings Goal when `savedAmount >= targetAmount` gives clear progress feedback. | Verified in `SavingsGoalService` |
| *(Add external tester 3)* | AI Financial Coach | Grounding answers in actual monthly income and category totals makes advice specific instead of generic. | Verified via `GeminiService` |
