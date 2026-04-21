package com.example.wallet_service.controller;

import com.example.wallet_service.dto.WalletOperationRequest;
import com.example.wallet_service.dto.WalletOperationResponse;
import com.example.wallet_service.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class WalletController {
    private final WalletService walletService;

    @PostMapping("/wallet")
    public ResponseEntity<WalletOperationResponse> processOperation(
            @Valid @RequestBody WalletOperationRequest request,
            @RequestHeader("X-Idempotency-Key") String idempotencyKey) {
        BigDecimal balance = walletService.processOperation(request, idempotencyKey);
        return ResponseEntity.ok(new WalletOperationResponse(request.getWalletId(), balance));
    }

    @GetMapping("/wallets/{WALLET_UUID}")
    public ResponseEntity<WalletOperationResponse> getBalance(
            @PathVariable("WALLET_UUID") UUID walletId) {
        BigDecimal balance = walletService.getBalance(walletId);
        return ResponseEntity.ok(new WalletOperationResponse(walletId, balance));
    }
}