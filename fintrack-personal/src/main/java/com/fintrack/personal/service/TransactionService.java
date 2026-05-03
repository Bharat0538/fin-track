package com.fintrack.personal.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.personal.dto.TransactionRequest;
import com.fintrack.personal.dto.TransactionResponse;
import com.fintrack.personal.entity.BankAccount;
import com.fintrack.personal.entity.Category;
import com.fintrack.personal.entity.Transaction;
import com.fintrack.personal.repository.BankAccountRepository;
import com.fintrack.personal.repository.CategoryRepository;
import com.fintrack.personal.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.context.ApplicationEventPublisher;
import com.fintrack.common.event.TransactionCreatedEvent;
import com.fintrack.common.event.TransactionDeletedEvent;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final BankAccountRepository accountRepository;
    private final CategoryRepository categoryRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public TransactionResponse createTransaction(String userId, TransactionRequest request) {
        BankAccount account = null;
        if (request.getAccountId() != null) {
            account = accountRepository.findByIdAndUserId(request.getAccountId(), userId)
                    .orElseThrow(() -> new BusinessException("ACCOUNT_NOT_FOUND", "Bank account not found"));
        }

        Category category = null;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findByIdAndUserIdOrIdAndIsSystemTrue(request.getCategoryId(), userId, request.getCategoryId())
                    .orElseThrow(() -> new BusinessException("CATEGORY_NOT_FOUND", "Category not found"));
        }

        Transaction transaction = Transaction.builder()
                .userId(userId)
                .accountId(request.getAccountId())
                .category(category)
                .amount(request.getAmount())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .type(request.getType())
                .merchant(request.getMerchant())
                .description(request.getDescription())
                .notes(request.getNotes())
                .transactionDate(request.getTransactionDate())
                .isRecurring(request.getIsRecurring() != null ? request.getIsRecurring() : false)
                .receiptUrl(request.getReceiptUrl())
                .tags(request.getTags())
                .isExcludedFromBudget(request.getIsExcludedFromBudget() != null ? request.getIsExcludedFromBudget() : false)
                .externalRef(request.getExternalRef())
                .build();

        Transaction saved = transactionRepository.save(transaction);

        // Update Account Balance
        if (account != null) {
            updateAccountBalance(account, request.getAmount(), request.getType());
        }

        eventPublisher.publishEvent(new TransactionCreatedEvent(
                this,
                saved.getId(),
                saved.getUserId(),
                saved.getAmount(),
                saved.getType(),
                saved.getTransactionDate(),
                category != null ? category.getName() : null,
                saved.getDescription(),
                Boolean.TRUE.equals(saved.getIsExcludedFromBudget())
        ));

        return mapToResponse(saved, account, category);
    }

    public Page<TransactionResponse> getTransactions(String userId, String accountId, Pageable pageable) {
        Page<Transaction> transactions;
        if (accountId != null) {
            transactions = transactionRepository.findByUserIdAndAccountId(userId, accountId, pageable);
        } else {
            transactions = transactionRepository.findByUserId(userId, pageable);
        }

        return transactions.map(txn -> {
            BankAccount account = txn.getAccountId() != null ? accountRepository.findById(txn.getAccountId()).orElse(null) : null;
            return mapToResponse(txn, account, txn.getCategory());
        });
    }

    public TransactionResponse getTransactionById(String id, String userId) {
        Transaction txn = transactionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("TRANSACTION_NOT_FOUND", "Transaction not found"));
        
        BankAccount account = txn.getAccountId() != null ? accountRepository.findById(txn.getAccountId()).orElse(null) : null;
        
        return mapToResponse(txn, account, txn.getCategory());
    }

    @Transactional
    public void deleteTransaction(String id, String userId) {
        Transaction txn = transactionRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("TRANSACTION_NOT_FOUND", "Transaction not found"));
        
        // Revert Account Balance
        if (txn.getAccountId() != null) {
            BankAccount account = accountRepository.findByIdAndUserId(txn.getAccountId(), userId).orElse(null);
            if (account != null) {
                // Reverse operation
                String reverseType = "INCOME".equals(txn.getType()) ? "EXPENSE" : "INCOME";
                updateAccountBalance(account, txn.getAmount(), reverseType);
            }
        }

        transactionRepository.delete(txn);

        eventPublisher.publishEvent(new TransactionDeletedEvent(
                this,
                txn.getId(),
                txn.getUserId(),
                txn.getAmount(),
                txn.getType(),
                txn.getTransactionDate(),
                txn.getCategory() != null ? txn.getCategory().getName() : null,
                Boolean.TRUE.equals(txn.getIsExcludedFromBudget())
        ));
    }

    private void updateAccountBalance(BankAccount account, BigDecimal amount, String type) {
        BigDecimal current = account.getCurrentBalance() != null ? account.getCurrentBalance() : BigDecimal.ZERO;
        
        if ("INCOME".equalsIgnoreCase(type)) {
            account.setCurrentBalance(current.add(amount));
        } else if ("EXPENSE".equalsIgnoreCase(type)) {
            account.setCurrentBalance(current.subtract(amount));
        }
        account.setBalanceAsOf(LocalDateTime.now());
        accountRepository.save(account);
    }

    private TransactionResponse mapToResponse(Transaction txn, BankAccount account, Category category) {
        return TransactionResponse.builder()
                .id(txn.getId())
                .userId(txn.getUserId())
                .accountId(txn.getAccountId())
                .categoryId(category != null ? category.getId() : null)
                .accountName(account != null ? account.getAccountName() : null)
                .categoryName(category != null ? category.getName() : null)
                .amount(txn.getAmount())
                .currency(txn.getCurrency())
                .type(txn.getType())
                .merchant(txn.getMerchant())
                .description(txn.getDescription())
                .notes(txn.getNotes())
                .transactionDate(txn.getTransactionDate())
                .isRecurring(txn.getIsRecurring())
                .receiptUrl(txn.getReceiptUrl())
                .tags(txn.getTags())
                .isExcludedFromBudget(txn.getIsExcludedFromBudget())
                .externalRef(txn.getExternalRef())
                .createdAt(txn.getCreatedAt())
                .updatedAt(txn.getUpdatedAt())
                .build();
    }
}
