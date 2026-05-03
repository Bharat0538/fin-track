package com.fintrack.report.service;

import com.fintrack.expense.entity.Expense;
import com.fintrack.expense.repository.ExpenseRepository;
import com.fintrack.personal.entity.Transaction;
import com.fintrack.personal.repository.BankAccountRepository;
import com.fintrack.personal.repository.TransactionRepository;
import com.fintrack.report.dto.*;
import com.fintrack.savings.repository.SavingsGoalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MMM yyyy");

    private final ExpenseRepository expenseRepository;
    private final TransactionRepository transactionRepository;
    private final BankAccountRepository bankAccountRepository;
    private final SavingsGoalRepository savingsGoalRepository;

    public FinancialSummaryResponse getSummary(String userId) {
        LocalDate thirtyDaysAgo = LocalDate.now().minusDays(30);

        BigDecimal totalBalance = Optional.ofNullable(bankAccountRepository.sumBalanceByUserId(userId)).orElse(BigDecimal.ZERO);
        BigDecimal monthlyIncome = Optional.ofNullable(transactionRepository.sumAmountByUserIdAndTypeAndDateAfter(userId, "INCOME", thirtyDaysAgo)).orElse(BigDecimal.ZERO);
        BigDecimal personalExpenses = Optional.ofNullable(transactionRepository.sumAmountByUserIdAndTypeAndDateAfter(userId, "EXPENSE", thirtyDaysAgo)).orElse(BigDecimal.ZERO);
        BigDecimal businessExpenses = Optional.ofNullable(expenseRepository.sumAmountByUserIdAndDateAfter(userId, thirtyDaysAgo)).orElse(BigDecimal.ZERO);

        BigDecimal totalMonthlyExpenses = personalExpenses.add(businessExpenses);

        BigDecimal currentSavings = savingsGoalRepository.sumCurrentAmountByUserId(userId);
        BigDecimal targetSavings = savingsGoalRepository.sumTargetAmountByUserId(userId);

        BigDecimal savingsProgress = BigDecimal.ZERO;
        if (targetSavings != null && targetSavings.compareTo(BigDecimal.ZERO) > 0 && currentSavings != null) {
            savingsProgress = currentSavings.multiply(new BigDecimal("100")).divide(targetSavings, 2, RoundingMode.HALF_UP);
        }

        List<SpendingByCategory> topCategories = getSpendingBreakdown(userId).getBreakdown().stream()
                .limit(5)
                .collect(Collectors.toList());

        return FinancialSummaryResponse.builder()
                .totalBalance(totalBalance)
                .monthlyIncome(monthlyIncome)
                .monthlyExpenses(totalMonthlyExpenses)
                .savingsProgress(savingsProgress)
                .topSpendingCategories(topCategories)
                .build();
    }

    public SpendingReportResponse getSpendingBreakdown(String userId) {
        Map<String, BigDecimal> breakdownMap = new HashMap<>();

        List<Object[]> personalBreakdown = transactionRepository.sumAmountByUserIdGroupByCategory(userId);
        for (Object[] row : personalBreakdown) {
            String cat = (String) row[0];
            BigDecimal amt = (BigDecimal) row[1];
            breakdownMap.put(cat, breakdownMap.getOrDefault(cat, BigDecimal.ZERO).add(amt));
        }

        List<Object[]> businessBreakdown = expenseRepository.sumAmountByUserIdGroupByCategory(userId);
        for (Object[] row : businessBreakdown) {
            String cat = (String) row[0];
            BigDecimal amt = (BigDecimal) row[1];
            breakdownMap.put(cat, breakdownMap.getOrDefault(cat, BigDecimal.ZERO).add(amt));
        }

        BigDecimal total = breakdownMap.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<SpendingByCategory> list = breakdownMap.entrySet().stream()
                .map(e -> toBreakdownItem(e.getKey(), e.getValue(), total))
                .sorted((a, b) -> b.getAmount().compareTo(a.getAmount()))
                .collect(Collectors.toList());

        return SpendingReportResponse.builder()
                .totalSpent(total)
                .breakdown(list)
                .build();
    }

    public SpendingAnalyticsResponse getPersonalAnalytics(String userId) {
        List<Transaction> expenses = transactionRepository.findByUserIdAndType(userId, "EXPENSE").stream()
                .filter(transaction -> !Boolean.TRUE.equals(transaction.getIsExcludedFromBudget()))
                .collect(Collectors.toList());
        return buildTransactionAnalytics(expenses);
    }

    public SpendingAnalyticsResponse getExpenseAnalytics(String userId) {
        List<Expense> approvedExpenses = expenseRepository.findByUserId(userId).stream()
                .filter(expense -> "APPROVED".equals(expense.getStatus()))
                .collect(Collectors.toList());
        return buildExpenseAnalytics(approvedExpenses);
    }

    private SpendingAnalyticsResponse buildTransactionAnalytics(List<Transaction> transactions) {
        Map<String, BigDecimal> categoryTotals = new HashMap<>();
        Map<String, BigDecimal> merchantTotals = new HashMap<>();
        Map<YearMonth, BigDecimal> monthlyTotals = new TreeMap<>();
        Map<String, RecurringAccumulator> recurringBuckets = new HashMap<>();

        List<TopSpendItem> topExpenses = transactions.stream()
                .sorted((a, b) -> b.getAmount().compareTo(a.getAmount()))
                .limit(5)
                .map(transaction -> TopSpendItem.builder()
                        .title(transaction.getDescription() != null && !transaction.getDescription().isBlank() ? transaction.getDescription() : categoryName(transaction))
                        .subtitle(merchantName(transaction))
                        .date(transaction.getTransactionDate() != null ? transaction.getTransactionDate().toString() : "")
                        .amount(transaction.getAmount())
                        .build())
                .collect(Collectors.toList());

        for (Transaction transaction : transactions) {
            String category = categoryName(transaction);
            String merchant = merchantName(transaction);
            categoryTotals.merge(category, transaction.getAmount(), BigDecimal::add);
            merchantTotals.merge(merchant, transaction.getAmount(), BigDecimal::add);

            if (transaction.getTransactionDate() != null) {
                monthlyTotals.merge(YearMonth.from(transaction.getTransactionDate()), transaction.getAmount(), BigDecimal::add);
            }

            String recurringKey = normalize(merchant) + "|" + transaction.getAmount();
            recurringBuckets.computeIfAbsent(recurringKey, key -> new RecurringAccumulator(merchant, transaction.getAmount()))
                    .increment();
        }

        return buildAnalyticsResponse(categoryTotals, merchantTotals, monthlyTotals, topExpenses, recurringBuckets);
    }

    private SpendingAnalyticsResponse buildExpenseAnalytics(List<Expense> expenses) {
        Map<String, BigDecimal> categoryTotals = new HashMap<>();
        Map<String, BigDecimal> merchantTotals = new HashMap<>();
        Map<YearMonth, BigDecimal> monthlyTotals = new TreeMap<>();
        Map<String, RecurringAccumulator> recurringBuckets = new HashMap<>();

        List<TopSpendItem> topExpenses = expenses.stream()
                .sorted((a, b) -> b.getAmount().compareTo(a.getAmount()))
                .limit(5)
                .map(expense -> TopSpendItem.builder()
                        .title(expense.getDescription() != null && !expense.getDescription().isBlank() ? expense.getDescription() : categoryName(expense))
                        .subtitle(merchantName(expense))
                        .date(expense.getExpenseDate() != null ? expense.getExpenseDate().toString() : "")
                        .amount(expense.getAmount())
                        .build())
                .collect(Collectors.toList());

        for (Expense expense : expenses) {
            String category = categoryName(expense);
            String merchant = merchantName(expense);
            categoryTotals.merge(category, expense.getAmount(), BigDecimal::add);
            merchantTotals.merge(merchant, expense.getAmount(), BigDecimal::add);

            if (expense.getExpenseDate() != null) {
                monthlyTotals.merge(YearMonth.from(expense.getExpenseDate()), expense.getAmount(), BigDecimal::add);
            }

            String recurringKey = normalize(merchant) + "|" + expense.getAmount();
            recurringBuckets.computeIfAbsent(recurringKey, key -> new RecurringAccumulator(merchant, expense.getAmount()))
                    .increment();
        }

        return buildAnalyticsResponse(categoryTotals, merchantTotals, monthlyTotals, topExpenses, recurringBuckets);
    }

    private SpendingAnalyticsResponse buildAnalyticsResponse(
            Map<String, BigDecimal> categoryTotals,
            Map<String, BigDecimal> merchantTotals,
            Map<YearMonth, BigDecimal> monthlyTotals,
            List<TopSpendItem> topExpenses,
            Map<String, RecurringAccumulator> recurringBuckets
    ) {
        BigDecimal totalSpent = categoryTotals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<SpendingByCategory> categoryBreakdown = categoryTotals.entrySet().stream()
                .map(entry -> toBreakdownItem(entry.getKey(), entry.getValue(), totalSpent))
                .sorted((a, b) -> b.getAmount().compareTo(a.getAmount()))
                .collect(Collectors.toList());

        List<MonthlySpendPoint> monthlyTrend = monthlyTotals.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .skip(Math.max(monthlyTotals.size() - 6, 0))
                .map(entry -> MonthlySpendPoint.builder()
                        .label(entry.getKey().format(MONTH_FORMAT))
                        .amount(entry.getValue())
                        .build())
                .collect(Collectors.toList());

        List<RecurringSpendItem> recurringSpend = recurringBuckets.values().stream()
                .filter(bucket -> bucket.occurrences >= 2)
                .sorted((a, b) -> b.amount.compareTo(a.amount))
                .map(bucket -> RecurringSpendItem.builder()
                        .merchant(bucket.merchant)
                        .amount(bucket.amount)
                        .occurrences(bucket.occurrences)
                        .build())
                .collect(Collectors.toList());

        BigDecimal recurringSpendTotal = recurringSpend.stream()
                .map(RecurringSpendItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map.Entry<String, BigDecimal> highestCategory = categoryTotals.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(Map.entry("None", BigDecimal.ZERO));
        Map.Entry<String, BigDecimal> highestMerchant = merchantTotals.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElse(Map.entry("None", BigDecimal.ZERO));

        return SpendingAnalyticsResponse.builder()
                .totalSpent(totalSpent)
                .recurringSpendTotal(recurringSpendTotal)
                .highestCategory(highestCategory.getKey())
                .highestCategoryAmount(highestCategory.getValue())
                .highestMerchant(highestMerchant.getKey())
                .highestMerchantAmount(highestMerchant.getValue())
                .categoryBreakdown(categoryBreakdown)
                .monthlyTrend(monthlyTrend)
                .topExpenses(topExpenses)
                .recurringSpend(recurringSpend)
                .build();
    }

    private SpendingByCategory toBreakdownItem(String category, BigDecimal amount, BigDecimal total) {
        BigDecimal percentage = BigDecimal.ZERO;
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            percentage = amount.multiply(new BigDecimal("100")).divide(total, 2, RoundingMode.HALF_UP);
        }

        return SpendingByCategory.builder()
                .category(category)
                .amount(amount)
                .percentage(percentage)
                .build();
    }

    private String categoryName(Transaction transaction) {
        return transaction.getCategory() != null && transaction.getCategory().getName() != null
                ? transaction.getCategory().getName()
                : "Uncategorized";
    }

    private String merchantName(Transaction transaction) {
        return transaction.getMerchant() != null && !transaction.getMerchant().isBlank()
                ? transaction.getMerchant()
                : "Unknown Merchant";
    }

    private String categoryName(Expense expense) {
        return expense.getCategory() != null && !expense.getCategory().isBlank()
                ? expense.getCategory()
                : "Uncategorized";
    }

    private String merchantName(Expense expense) {
        return expense.getMerchant() != null && !expense.getMerchant().isBlank()
                ? expense.getMerchant()
                : "Unknown Merchant";
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase();
    }

    private static class RecurringAccumulator {
        private final String merchant;
        private final BigDecimal amount;
        private long occurrences;

        private RecurringAccumulator(String merchant, BigDecimal amount) {
            this.merchant = merchant;
            this.amount = amount;
            this.occurrences = 0;
        }

        private void increment() {
            this.occurrences += 1;
        }
    }
}
