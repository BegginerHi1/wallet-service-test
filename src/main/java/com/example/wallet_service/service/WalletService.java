package com.example.wallet_service.service;

import com.example.wallet_service.dto.WalletOperationRequest;
import com.example.wallet_service.entity.Transaction;
import com.example.wallet_service.entity.Wallet;
import com.example.wallet_service.exception.InsufficientFundsException;
import com.example.wallet_service.exception.WalletNotFoundException;
import com.example.wallet_service.general.OperationType;
import com.example.wallet_service.repository.TransactionRepository;
import com.example.wallet_service.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WalletService {
    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;

    @Transactional
    public BigDecimal processOperation(WalletOperationRequest request, String idempotencyKey) {
        if (transactionRepository.existsByIdempotencyKey(idempotencyKey)) {
            return walletRepository.findById(request.getWalletId()).orElseThrow(()
                            -> new WalletNotFoundException("Wallet not found %s".formatted(request.getWalletId())))
                    .getBalance();
        }

        Wallet wallet = walletRepository.findByIdForUpdate(request.getWalletId()).orElseThrow(()
                -> new WalletNotFoundException("Wallet not found: %s".formatted(request.getWalletId())));

        if (request.getOperationType() == OperationType.WITHDRAW
                && wallet.getBalance().compareTo(request.getAmount()) < 0) {
            throw new InsufficientFundsException(String.format(
                    "Balance %s is less than withdraw amount %s", wallet.getBalance(), request.getAmount())
            );
        }

        BigDecimal newBalance = request.getOperationType() == OperationType.DEPOSIT
                ? wallet.getBalance().add(request.getAmount())
                : wallet.getBalance().subtract(request.getAmount());

        Transaction transaction = Transaction.builder()
                .walletId(wallet.getId())
                .amount(request.getAmount())
                .operationType(request.getOperationType())
                .idempotencyKey(idempotencyKey)
                .createdAt(LocalDateTime.now())
                .build();
        transactionRepository.save(transaction);

        wallet.setBalance(newBalance);

        return newBalance;
    }

    public BigDecimal getBalance(UUID walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found: %s".formatted(walletId)))
                .getBalance();
    }
}