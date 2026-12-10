package com.personal.finance.manager.transaction.repository;

import com.personal.finance.manager.transaction.entity.Transaction;
import com.personal.finance.manager.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Repository interface for managing Transaction database entities.
 * Provides custom JPQL queries for filtering, net savings calculations, and monthly/yearly aggregations.
 */
@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    /**
     * Finds a transaction by ID owned by a specific user.
     */
    Optional<Transaction> findByIdAndUser(Long id, User user);

    /**
     * Checks if any transaction exists associated with a category ID.
     */
    boolean existsByCategoryId(Long categoryId);

    /**
     * Finds transactions belonging to a user matching optional filters (date range, category, type) ordered by date descending.
     */
    @Query("SELECT t FROM Transaction t WHERE t.user = :user AND " +
           "(:startDate IS NULL OR t.date >= :startDate) AND " +
           "(:endDate IS NULL OR t.date <= :endDate) AND " +
           "(:categoryId IS NULL OR t.category.id = :categoryId) AND " +
           "(:type IS NULL OR t.type = :type) " +
           "ORDER BY t.date DESC")
    List<Transaction> findFilteredTransactions(
            @Param("user") User user, 
            @Param("startDate") LocalDate startDate, 
            @Param("endDate") LocalDate endDate, 
            @Param("categoryId") Long categoryId,
            @Param("type") com.personal.finance.manager.transaction.entity.TransactionType type);

    /**
     * Sums net transaction amount (Income - Expense) for a user between start and end dates.
     */
    @Query("SELECT COALESCE(SUM(CASE WHEN t.type = 'INCOME' THEN t.amount ELSE -t.amount END), 0) " +
           "FROM Transaction t WHERE t.user = :user AND t.date >= :startDate AND t.date <= :endDate")
    java.math.BigDecimal sumNetTransactionsBetweenDates(
            @Param("user") User user,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    /**
     * Aggregates user-owned transactions over a half-open date range.
     * Keeps the indexed date column unwrapped for range scans on idx_user_date.
     */
    @Query("SELECT t.category.name, t.type, SUM(t.amount) " +
           "FROM Transaction t " +
           "WHERE t.user = :user AND t.date >= :startInclusive AND t.date < :endExclusive " +
           "GROUP BY t.category.name, t.type")
    List<Object[]> aggregateTransactionsBetweenDates(
            @Param("user") User user,
            @Param("startInclusive") LocalDate startInclusive,
            @Param("endExclusive") LocalDate endExclusive);
}
