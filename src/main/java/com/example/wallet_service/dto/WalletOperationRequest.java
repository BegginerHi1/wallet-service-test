package com.example.wallet_service.dto;

import com.example.wallet_service.general.OperationType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class WalletOperationRequest {
    @NotNull(message = "walletId is required")
    private UUID walletId;
    @NotNull(message = "operationType is required")
    private OperationType operationType;
    @NotNull(message = "amount is required")
    @Positive(message = "amount must be positive")
    private BigDecimal amount;
}