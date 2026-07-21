package com.banking.models.services;

import com.banking.exceptions.BusinessException;
import com.banking.models.dto.TransferRequest;
import com.banking.models.entities.BankAccount;
import com.banking.models.entities.TransactionHistory;
import com.banking.models.repositories.BankAccountRepository;
import com.banking.models.repositories.TransactionHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Service
@RequiredArgsConstructor
public class BankAccountService {

    private final BankAccountRepository bankAccountRepository;
    private final TransactionHistoryRepository transactionHistoryRepository;

    @Transactional
    public TransactionHistory transfer(TransferRequest request) {
        if (request.getSourceAccountNumber().equals(request.getTargetAccountNumber())) {
            throw new BusinessException(400, "Tài khoản nguồn và tài khoản đích không được trùng nhau");
        }

        BankAccount sourceAccount = bankAccountRepository.findByAccountNumber(request.getSourceAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Tài khoản nguồn không tồn tại"));

        BankAccount targetAccount = bankAccountRepository.findByAccountNumber(request.getTargetAccountNumber())
                .orElseThrow(() -> new BusinessException(404, "Tài khoản đích không tồn tại"));

        if (sourceAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản nguồn đang bị khóa hoặc không hoạt động");
        }

        if (targetAccount.getStatus() != BankAccount.AccountStatus.ACTIVE) {
            throw new BusinessException(400, "Tài khoản đích đang bị khóa hoặc không hoạt động");
        }

        if (sourceAccount.getBalance().compareTo(request.getAmount()) < 0) {
            throw new BusinessException(400, "Số dư tài khoản không đủ để thực hiện giao dịch");
        }

        // Logic kiểm tra Daily Limit theo ngày (từ 00:00:00 đến 23:59:59 ngày hiện tại)
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);

        BigDecimal todayTotal = transactionHistoryRepository.calculateTotalAmountToday(
                sourceAccount.getAccountNumber(), startOfDay, endOfDay);

        if (todayTotal == null) {
            todayTotal = BigDecimal.ZERO;
        }

        BigDecimal newTotal = todayTotal.add(request.getAmount());

        if (sourceAccount.getDailyLimit() != null && newTotal.compareTo(sourceAccount.getDailyLimit()) > 0) {
            throw new BusinessException(429, "Quý khách đã vượt hạn mức giao dịch trong ngày");
        }

        // Trừ tiền nguồn và cộng tiền đích
        sourceAccount.setBalance(sourceAccount.getBalance().subtract(request.getAmount()));
        targetAccount.setBalance(targetAccount.getBalance().add(request.getAmount()));

        bankAccountRepository.save(sourceAccount);
        bankAccountRepository.save(targetAccount);

        // Lưu lịch sử giao dịch
        TransactionHistory transactionHistory = TransactionHistory.builder()
                .sourceAccountNumber(sourceAccount.getAccountNumber())
                .targetAccountNumber(targetAccount.getAccountNumber())
                .amount(request.getAmount())
                .transactionTime(LocalDateTime.now())
                .status("SUCCESS")
                .description(request.getDescription() != null ? request.getDescription() : "Chuyển tiền qua API")
                .build();

        return transactionHistoryRepository.save(transactionHistory);
    }

    @Transactional
    public BankAccount updateDailyLimit(String accountNumber, BigDecimal newLimit) {
        BankAccount account = bankAccountRepository.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new BusinessException(404, "Tài khoản không tồn tại"));

        account.setDailyLimit(newLimit);
        return bankAccountRepository.save(account);
    }
}
