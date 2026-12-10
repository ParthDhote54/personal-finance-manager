package com.personal.finance.manager.report.service;

import com.personal.finance.manager.exception.ResourceNotFoundException;
import com.personal.finance.manager.report.dto.MonthlyReportResponse;
import com.personal.finance.manager.report.dto.YearlyReportResponse;
import com.personal.finance.manager.transaction.entity.TransactionType;
import com.personal.finance.manager.transaction.repository.TransactionRepository;
import com.personal.finance.manager.user.entity.User;
import com.personal.finance.manager.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Service aggregating user transaction data for monthly and yearly financial reports.
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    /**
     * Aggregates transactions for a specific month and year into a monthly financial summary.
     *
     * @param userId ID of the authenticated user
     * @param year   target year
     * @param month  target month (1-12)
     * @return monthly report containing category breakdowns and net savings
     */
    @Transactional(readOnly = true)
    public MonthlyReportResponse getMonthlyReport(Long userId, int year, int month) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        LocalDate start = LocalDate.of(year, month, 1);
        List<Object[]> aggregates = transactionRepository.aggregateTransactionsBetweenDates(user, start, start.plusMonths(1));

        Map<String, BigDecimal> totalIncome = new HashMap<>();
        Map<String, BigDecimal> totalExpenses = new HashMap<>();
        BigDecimal netSavings = BigDecimal.ZERO;

        for (Object[] row : aggregates) {
            String category = (String) row[0];
            TransactionType type = (TransactionType) row[1];
            BigDecimal amount = (BigDecimal) row[2];

            if (type == TransactionType.INCOME) {
                totalIncome.put(category, amount);
                netSavings = netSavings.add(amount);
            } else {
                totalExpenses.put(category, amount);
                netSavings = netSavings.subtract(amount);
            }
        }

        return MonthlyReportResponse.builder()
                .month(month)
                .year(year)
                .totalIncome(totalIncome)
                .totalExpenses(totalExpenses)
                .netSavings(netSavings)
                .build();
    }

    /**
     * Aggregates transactions for a specific year into a yearly financial summary.
     *
     * @param userId ID of the authenticated user
     * @param year   target year
     * @return yearly report containing category breakdowns and net savings
     */
    @Transactional(readOnly = true)
    public YearlyReportResponse getYearlyReport(Long userId, int year) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        LocalDate start = LocalDate.of(year, 1, 1);
        List<Object[]> aggregates = transactionRepository.aggregateTransactionsBetweenDates(user, start, start.plusYears(1));

        Map<String, BigDecimal> totalIncome = new HashMap<>();
        Map<String, BigDecimal> totalExpenses = new HashMap<>();
        BigDecimal netSavings = BigDecimal.ZERO;

        for (Object[] row : aggregates) {
            String category = (String) row[0];
            TransactionType type = (TransactionType) row[1];
            BigDecimal amount = (BigDecimal) row[2];

            if (type == TransactionType.INCOME) {
                totalIncome.put(category, amount);
                netSavings = netSavings.add(amount);
            } else {
                totalExpenses.put(category, amount);
                netSavings = netSavings.subtract(amount);
            }
        }

        return YearlyReportResponse.builder()
                .year(year)
                .totalIncome(totalIncome)
                .totalExpenses(totalExpenses)
                .netSavings(netSavings)
                .build();
    }
}
