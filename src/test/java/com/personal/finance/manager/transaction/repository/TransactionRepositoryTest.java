package com.personal.finance.manager.transaction.repository;

import com.personal.finance.manager.category.entity.Category;
import com.personal.finance.manager.category.entity.CategoryType;
import com.personal.finance.manager.category.repository.CategoryRepository;
import com.personal.finance.manager.transaction.entity.Transaction;
import com.personal.finance.manager.transaction.entity.TransactionType;
import com.personal.finance.manager.user.entity.User;
import com.personal.finance.manager.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TransactionRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void findFilteredTransactions_shouldFilterProperly() {
        // Setup
        User user = User.builder()
                .username("txnuser")
                .password("password")
                .fullName("Txn User")
                .build();
        entityManager.persist(user);

        Category incomeCat = Category.builder()
                .name("Salary")
                .type(CategoryType.INCOME)
                .user(user)
                .build();
        entityManager.persist(incomeCat);

        Category expenseCat = Category.builder()
                .name("Groceries")
                .type(CategoryType.EXPENSE)
                .user(user)
                .build();
        entityManager.persist(expenseCat);

        Transaction incomeTxn = Transaction.builder()
                .amount(new BigDecimal("1000"))
                .type(TransactionType.INCOME)
                .category(incomeCat)
                .description("Paycheck")
                .date(LocalDate.now())
                .user(user)
                .build();
        entityManager.persist(incomeTxn);

        Transaction expenseTxn = Transaction.builder()
                .amount(new BigDecimal("50"))
                .type(TransactionType.EXPENSE)
                .category(expenseCat)
                .description("Food")
                .date(LocalDate.now())
                .user(user)
                .build();
        entityManager.persist(expenseTxn);

        entityManager.flush();

        // Assert: Querying with only User ID returns both
        List<Transaction> allTxns = transactionRepository.findFilteredTransactions(user, null, null, null, null);
        assertThat(allTxns).hasSize(2);

        // Assert: Querying with INCOME categoryId returns only INCOME
        List<Transaction> incomeCategoryTxns = transactionRepository.findFilteredTransactions(user, null, null, incomeCat.getId(), null);
        assertThat(incomeCategoryTxns).hasSize(1);
        assertThat(incomeCategoryTxns.get(0).getCategory().getId()).isEqualTo(incomeCat.getId());

        // Assert: Querying with TransactionType.INCOME returns only INCOME
        List<Transaction> incomeTxns = transactionRepository.findFilteredTransactions(user, null, null, null, TransactionType.INCOME);
        assertThat(incomeTxns).hasSize(1);
        assertThat(incomeTxns.get(0).getType()).isEqualTo(TransactionType.INCOME);

        // Assert: Querying with TransactionType.EXPENSE returns only EXPENSE
        List<Transaction> expenseTxns = transactionRepository.findFilteredTransactions(user, null, null, null, TransactionType.EXPENSE);
        assertThat(expenseTxns).hasSize(1);
        assertThat(expenseTxns.get(0).getType()).isEqualTo(TransactionType.EXPENSE);
    }

    @Test
    void aggregateTransactionsBetweenDates_includesLeapDayAndExcludesOtherUsersAndEndBoundary() {
        User owner = User.builder().username("range-owner").password("password")
                .fullName("Range Owner").build();
        User other = User.builder().username("range-other").password("password")
                .fullName("Range Other").build();
        entityManager.persist(owner);
        entityManager.persist(other);

        Category ownerCategory = Category.builder().name("Range Salary")
                .type(CategoryType.INCOME).user(owner).build();
        Category otherCategory = Category.builder().name("Range Salary")
                .type(CategoryType.INCOME).user(other).build();
        entityManager.persist(ownerCategory);
        entityManager.persist(otherCategory);

        persistIncome(owner, ownerCategory, LocalDate.of(2024, 1, 31), "90.00");
        persistIncome(owner, ownerCategory, LocalDate.of(2024, 2, 1), "10.00");
        persistIncome(owner, ownerCategory, LocalDate.of(2024, 2, 29), "20.00");
        persistIncome(owner, ownerCategory, LocalDate.of(2024, 3, 1), "80.00");
        persistIncome(other, otherCategory, LocalDate.of(2024, 2, 15), "1000.00");
        persistIncome(owner, ownerCategory, LocalDate.of(2024, 12, 31), "7.00");
        persistIncome(owner, ownerCategory, LocalDate.of(2025, 1, 1), "500.00");
        entityManager.flush();

        List<Object[]> month = transactionRepository.aggregateTransactionsBetweenDates(
                owner, LocalDate.of(2024, 2, 1), LocalDate.of(2024, 3, 1));
        assertThat(month).hasSize(1);
        assertThat(month.get(0)[0]).isEqualTo("Range Salary");
        assertThat(month.get(0)[1]).isEqualTo(TransactionType.INCOME);
        assertThat((BigDecimal) month.get(0)[2]).isEqualByComparingTo("30.00");

        List<Object[]> year = transactionRepository.aggregateTransactionsBetweenDates(
                owner, LocalDate.of(2024, 1, 1), LocalDate.of(2025, 1, 1));
        assertThat(year).hasSize(1);
        assertThat((BigDecimal) year.get(0)[2]).isEqualByComparingTo("207.00");

        assertThat(transactionRepository.aggregateTransactionsBetweenDates(
                owner, LocalDate.of(2023, 2, 1), LocalDate.of(2023, 3, 1))).isEmpty();
    }

    private void persistIncome(User user, Category category, LocalDate date, String amount) {
        entityManager.persist(Transaction.builder()
                .user(user).category(category).type(TransactionType.INCOME)
                .date(date).amount(new BigDecimal(amount)).build());
    }
}
