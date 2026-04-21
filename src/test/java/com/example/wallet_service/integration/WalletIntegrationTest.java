package com.example.wallet_service.integration;

import com.example.wallet_service.AbstractIntegrationTest;
import com.example.wallet_service.dto.WalletOperationRequest;
import com.example.wallet_service.entity.Wallet;
import com.example.wallet_service.general.OperationType;
import com.example.wallet_service.repository.TransactionRepository;
import com.example.wallet_service.repository.WalletRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


public class WalletIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private WalletRepository walletRepository;
    @Autowired
    private TransactionRepository transactionRepository;
    private UUID walletId;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        walletRepository.deleteAll();
        Wallet wallet = new Wallet();
        wallet.setBalance(new BigDecimal("1000"));
        walletId = walletRepository.save(wallet).getId();
    }

    @Test
    void testDeposit() throws Exception {
        WalletOperationRequest request = buildRequest(walletId, OperationType.DEPOSIT, new BigDecimal("500"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID().toString())
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(1500));
    }

    @Test
    void testWithdraw() throws Exception {
        WalletOperationRequest request = buildRequest(walletId, OperationType.WITHDRAW, new BigDecimal("300"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID().toString())
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(700));
    }

    @Test
    void testInsufficientFunds() throws Exception {
        WalletOperationRequest request = buildRequest(walletId, OperationType.WITHDRAW, new BigDecimal("2000"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID().toString())
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(status().is(400))
                .andExpect(jsonPath("$.message").value(
                        "Balance 1000.00 is less than withdraw amount 2000"));
    }

    @Test
    void testWalletNotFound() throws Exception {
        UUID nonExistentId = UUID.randomUUID();
        WalletOperationRequest request = buildRequest(nonExistentId, OperationType.DEPOSIT, new BigDecimal("100"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID().toString())
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound())
                .andExpect(status().is(404))
                .andExpect(jsonPath("$.message").value("Wallet not found: " + nonExistentId));
    }

    @Test
    void testGetBalance() throws Exception {
        mockMvc.perform(get("/api/v1/wallets/" + walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(walletId.toString()))
                .andExpect(jsonPath("$.balance").value(1000));
    }

    @Test
    void testGetBalanceNotFound() throws Exception {
        UUID nonExistentId = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/wallets/" + nonExistentId))
                .andExpect(status().isNotFound())
                .andExpect(status().is(404))
                .andExpect(jsonPath("$.message").value("Wallet not found: " + nonExistentId));
    }

    @Test
    void testIdempotency() throws Exception {
        WalletOperationRequest request = buildRequest(walletId, OperationType.DEPOSIT, new BigDecimal("500"));
        String idempotencyKey = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", idempotencyKey)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", idempotencyKey)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500));
    }

    @Test
    void testValidationMissingWalletId() throws Exception {
        WalletOperationRequest request = buildRequest(null, OperationType.DEPOSIT, new BigDecimal("500"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID().toString())
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(status().is(400))
                .andExpect(jsonPath("$.message").value("walletId: walletId is required"));
    }

    @Test
    void testValidationNegativeAmount() throws Exception {
        WalletOperationRequest request = buildRequest(walletId, OperationType.DEPOSIT, new BigDecimal("-100"));

        mockMvc.perform(post("/api/v1/wallet")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Idempotency-Key", UUID.randomUUID().toString())
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(status().is(400))
                .andExpect(jsonPath("$.message").value("amount: amount must be positive"));
    }

    @Test
    void testConcurrentDeposits() throws Exception {
        int numberOfThreads = 10;
        BigDecimal depositAmount = new BigDecimal("10.00");

        ExecutorService executor = Executors.newFixedThreadPool(numberOfThreads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numberOfThreads);

        for (int i = 0; i < numberOfThreads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();

                    WalletOperationRequest request = buildRequest(walletId, OperationType.DEPOSIT, depositAmount);

                    mockMvc.perform(post("/api/v1/wallet")
                            .contentType(MediaType.APPLICATION_JSON)
                            .header("X-Idempotency-Key", UUID.randomUUID().toString())
                            .content(objectMapper.writeValueAsString(request)));

                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();

        doneLatch.await();

        mockMvc.perform(get("/api/v1/wallets/" + walletId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1100.00));
    }

    private WalletOperationRequest buildRequest(UUID walletId, OperationType operationType, BigDecimal amount) {
        return WalletOperationRequest.builder()
                .walletId(walletId)
                .operationType(operationType)
                .amount(amount)
                .build();
    }
}
