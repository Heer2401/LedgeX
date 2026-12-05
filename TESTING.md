# LedgeX — Testing

Verification status of the five core domain rules defined in [`DESIGN.md`](./DESIGN.md).

## Rule Coverage Table

| Rule | Test file:line | If untested — what stops you |
| :--- | :--- | :--- |
| 1. Unique Email per User | Untested *(happy path only at [`UserServiceTest.java:15-28`](ledgex_backend/src/test/java/com/ledgex/auth/service/UserServiceTest.java#L15-L28))* | No negative-path unit test mocks `UserRepository.existsByEmail(...)` or asserts `BadRequestException` on duplicate registration. |
| 2. One Budget per Category per Month | Untested | No `BudgetServiceTest` exists; testing requires mocking `BudgetRepository` or running H2 integration tests against the compound unique constraint. |
| 3. Positive Monetary Amounts | Untested | No `@WebMvcTest` / `MockMvc` controller tests exist to trigger Jakarta Bean Validation (`@DecimalMin("0.01")`) on request DTOs. |
| 4. Blocked Contributions on Cancelled Goals & Auto-Completion | Untested | No `SavingsGoalServiceTest` exists to exercise `SavingsGoalService.contribute()` state transitions and `CANCELLED` guards. |
| 5. Strict User Data Isolation | Untested | No security integration test creates two Users with separate JWTs and asserts `ResourceNotFoundException` (404) on cross-user access. |

---

## Summary

- **Rules Tested:** **0 of 5** domain rules are currently verified by automated assertions (the two existing tests only exercise happy-path user registration and a live Gemini chat response).
- **One Weak Test & Why:** [`UserServiceTest.testRegister()`](ledgex_backend/src/test/java/com/ledgex/auth/service/UserServiceTest.java#L14-L28) is weak because it contains zero assertions (`assertNotNull` / `assertEquals`), does not roll back database state with `@Transactional`, and only checks that happy-path registration does not throw an exception.
