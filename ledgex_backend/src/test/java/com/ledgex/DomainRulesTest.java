package com.ledgex;

import com.ledgex.auth.dto.RegisterRequest;
import com.ledgex.auth.repository.UserRepository;
import com.ledgex.auth.security.JwtService;
import com.ledgex.auth.service.UserService;
import com.ledgex.budget.dto.BudgetRequest;
import com.ledgex.budget.repository.BudgetRepository;
import com.ledgex.budget.service.BudgetService;
import com.ledgex.common.exception.BadRequestException;
import com.ledgex.common.exception.ResourceNotFoundException;
import com.ledgex.auth.entity.User;
import com.ledgex.savings.dto.ContributionRequest;
import com.ledgex.savings.dto.SavingsGoalRequest;
import com.ledgex.savings.dto.SavingsGoalResponse;
import com.ledgex.savings.entity.SavingsGoal;
import com.ledgex.savings.enums.SavingsGoalStatus;
import com.ledgex.savings.repository.SavingsGoalRepository;
import com.ledgex.savings.service.SavingsGoalService;
import com.ledgex.transaction.dto.TransactionRequest;
import com.ledgex.transaction.enums.TransactionType;
import com.ledgex.transaction.repository.TransactionRepository;
import com.ledgex.transaction.service.TransactionService;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DomainRulesTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private UserDetailsService userDetailsService;
    @InjectMocks private UserService userService;

    @Mock private BudgetRepository budgetRepository;
    @Mock private TransactionRepository transactionRepository;
    @InjectMocks private BudgetService budgetService;

    @Mock private SavingsGoalRepository savingsGoalRepository;
    @InjectMocks private SavingsGoalService savingsGoalService;

    @InjectMocks private TransactionService transactionService;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private User buildUser(String email) {
        return User.builder()
                .firstName("Test")
                .lastName("User")
                .email(email)
                .password("encoded")
                .build();
    }

    @Test
    void rule1_uniqueEmailPerUser_rejectsDuplicateEmail() {
        when(userRepository.existsByEmail("nishka@ledgex.demo")).thenReturn(true);

        RegisterRequest request = RegisterRequest.builder()
                .firstName("Nishka")
                .lastName("Shah")
                .email("nishka@ledgex.demo")
                .password("password123")
                .build();

        assertThrows(BadRequestException.class, () -> userService.register(request));
    }

    @Test
    void rule2_oneBudgetPerCategoryPerMonth_rejectsDuplicateBudget() {
        User user = buildUser("nishka@ledgex.demo");
        when(userRepository.findByEmail("nishka@ledgex.demo")).thenReturn(Optional.of(user));
        when(budgetRepository.existsByUserIdAndCategoryAndMonthAndYear(null, "Food", 7, 2026)).thenReturn(true);

        BudgetRequest request = BudgetRequest.builder()
                .category("Food")
                .monthlyLimit(new BigDecimal("8000.00"))
                .month(7)
                .year(2026)
                .build();

        assertThrows(BadRequestException.class, () -> budgetService.create("nishka@ledgex.demo", request));
    }

    @Test
    void rule3_positiveMonetaryAmounts_rejectsZeroOrNegative() {
        TransactionRequest tx = TransactionRequest.builder()
                .title("Test")
                .amount(BigDecimal.ZERO)
                .type(TransactionType.EXPENSE)
                .category("Food")
                .transactionDate(LocalDate.now())
                .build();

        BudgetRequest budget = BudgetRequest.builder()
                .category("Food")
                .monthlyLimit(new BigDecimal("-10.00"))
                .month(7)
                .year(2026)
                .build();

        SavingsGoalRequest goal = SavingsGoalRequest.builder()
                .name("Laptop")
                .targetAmount(BigDecimal.ZERO)
                .targetDate(LocalDate.now().plusDays(10))
                .build();

        ContributionRequest contribution = ContributionRequest.builder()
                .amount(BigDecimal.ZERO)
                .build();

        assertFalse(validator.validate(tx).isEmpty());
        assertFalse(validator.validate(budget).isEmpty());
        assertFalse(validator.validate(goal).isEmpty());
        assertFalse(validator.validate(contribution).isEmpty());
    }

    @Test
    void rule4_cancelledGoalBlocksContribution_andTargetAutoCompletes() {
        User user = buildUser("nishka@ledgex.demo");
        when(userRepository.findByEmail("nishka@ledgex.demo")).thenReturn(Optional.of(user));

        SavingsGoal cancelledGoal = SavingsGoal.builder()
                .user(user)
                .name("Cancelled Goal")
                .targetAmount(new BigDecimal("10000.00"))
                .savedAmount(new BigDecimal("1000.00"))
                .targetDate(LocalDate.now().plusMonths(1))
                .status(SavingsGoalStatus.CANCELLED)
                .build();
        when(savingsGoalRepository.findByIdAndUserId(1L, null)).thenReturn(Optional.of(cancelledGoal));

        ContributionRequest req = ContributionRequest.builder().amount(new BigDecimal("500.00")).build();
        assertThrows(BadRequestException.class, () -> savingsGoalService.contribute("nishka@ledgex.demo", 1L, req));

        SavingsGoal activeGoal = SavingsGoal.builder()
                .user(user)
                .name("New Phone")
                .targetAmount(new BigDecimal("60000.00"))
                .savedAmount(new BigDecimal("55000.00"))
                .targetDate(LocalDate.now().plusMonths(1))
                .status(SavingsGoalStatus.IN_PROGRESS)
                .build();
        when(savingsGoalRepository.findByIdAndUserId(2L, null)).thenReturn(Optional.of(activeGoal));
        when(savingsGoalRepository.save(any(SavingsGoal.class))).thenAnswer(inv -> inv.getArgument(0));

        ContributionRequest finishReq = ContributionRequest.builder().amount(new BigDecimal("5000.00")).build();
        SavingsGoalResponse result = savingsGoalService.contribute("nishka@ledgex.demo", 2L, finishReq);

        assertEquals(SavingsGoalStatus.COMPLETED, result.getStatus());
        assertEquals(new BigDecimal("60000.00"), result.getSavedAmount());
    }

    @Test
    void rule5_strictUserDataIsolation_blocksAccessToAnotherUsersTransaction() {
        User otherUser = buildUser("other@ledgex.demo");
        when(userRepository.findByEmail("other@ledgex.demo")).thenReturn(Optional.of(otherUser));
        when(transactionRepository.findByIdAndUserId(99L, null)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> transactionService.getById("other@ledgex.demo", 99L));
    }
}
