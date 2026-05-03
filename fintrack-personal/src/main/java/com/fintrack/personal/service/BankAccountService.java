package com.fintrack.personal.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.personal.dto.BankAccountRequest;
import com.fintrack.personal.dto.BankAccountResponse;
import com.fintrack.personal.entity.BankAccount;
import com.fintrack.personal.repository.BankAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class BankAccountService {

    private final BankAccountRepository accountRepository;

    @Transactional
    public BankAccountResponse createAccount(String userId, BankAccountRequest request) {
        BankAccount account = BankAccount.builder()
                .userId(userId)
                .accountName(request.getAccountName())
                .institution(request.getInstitution())
                .accountType(request.getAccountType())
                .accountNumberMasked(request.getAccountNumberMasked())
                .currency(request.getCurrency() != null ? request.getCurrency() : "USD")
                .currentBalance(request.getCurrentBalance() != null ? request.getCurrentBalance() : BigDecimal.ZERO)
                .balanceAsOf(request.getBalanceAsOf() != null ? request.getBalanceAsOf() : LocalDateTime.now())
                .isActive(true)
                .color(request.getColor())
                .build();

        BankAccount saved = accountRepository.save(account);
        return mapToResponse(saved);
    }

    public Page<BankAccountResponse> getAccounts(String userId, Pageable pageable) {
        return accountRepository.findByUserId(userId, pageable)
                .map(this::mapToResponse);
    }

    public BankAccountResponse getAccountById(String id, String userId) {
        BankAccount account = accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("ACCOUNT_NOT_FOUND", "Bank account not found"));
        return mapToResponse(account);
    }

    @Transactional
    public BankAccountResponse updateAccount(String id, String userId, BankAccountRequest request) {
        BankAccount account = accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("ACCOUNT_NOT_FOUND", "Bank account not found"));

        account.setAccountName(request.getAccountName());
        account.setInstitution(request.getInstitution());
        account.setAccountType(request.getAccountType());
        account.setAccountNumberMasked(request.getAccountNumberMasked());
        
        if (request.getCurrency() != null) {
            account.setCurrency(request.getCurrency());
        }
        if (request.getColor() != null) {
            account.setColor(request.getColor());
        }
        
        // Manual balance updates via this endpoint if needed, but usually updated via transactions
        if (request.getCurrentBalance() != null) {
            account.setCurrentBalance(request.getCurrentBalance());
            account.setBalanceAsOf(LocalDateTime.now());
        }

        BankAccount saved = accountRepository.save(account);
        return mapToResponse(saved);
    }

    @Transactional
    public void deleteAccount(String id, String userId) {
        BankAccount account = accountRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("ACCOUNT_NOT_FOUND", "Bank account not found"));
        // Soft delete
        account.setIsActive(false);
        accountRepository.save(account);
    }

    private BankAccountResponse mapToResponse(BankAccount account) {
        return BankAccountResponse.builder()
                .id(account.getId())
                .userId(account.getUserId())
                .accountName(account.getAccountName())
                .institution(account.getInstitution())
                .accountType(account.getAccountType())
                .accountNumberMasked(account.getAccountNumberMasked())
                .currency(account.getCurrency())
                .currentBalance(account.getCurrentBalance())
                .balanceAsOf(account.getBalanceAsOf())
                .isActive(account.getIsActive())
                .color(account.getColor())
                .createdAt(account.getCreatedAt())
                .build();
    }
}
