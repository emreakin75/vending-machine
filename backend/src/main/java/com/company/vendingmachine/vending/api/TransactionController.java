package com.company.vendingmachine.vending.api;

import com.company.vendingmachine.shared.application.idempotency.IdempotencyOperation;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyResult;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyScope;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyService;
import com.company.vendingmachine.vending.api.request.InsertMoneyRequest;
import com.company.vendingmachine.vending.api.request.SelectProductRequest;
import com.company.vendingmachine.vending.api.response.PurchaseResponse;
import com.company.vendingmachine.vending.api.response.RefundResponse;
import com.company.vendingmachine.vending.api.response.TransactionResponse;
import com.company.vendingmachine.vending.application.VendingMachineApplicationService;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/machines/{machineId}/transactions")
public class TransactionController {

    private final VendingMachineApplicationService service;
    private final IdempotencyService idempotencyService;

    public TransactionController(
            VendingMachineApplicationService service,
            IdempotencyService idempotencyService) {
        this.service = service;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse start(@PathVariable String machineId) {
        return TransactionResponse.from(service.startTransaction(machineId));
    }

    @GetMapping("/{transactionId}")
    public TransactionResponse get(
            @PathVariable String machineId,
            @PathVariable UUID transactionId) {
        return TransactionResponse.from(service.getTransaction(machineId, new TransactionId(transactionId)));
    }

    @PostMapping("/{transactionId}/money")
    public ResponseEntity<TransactionResponse> insertMoney(
            @PathVariable String machineId,
            @PathVariable UUID transactionId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody InsertMoneyRequest request) {
        TransactionId domainTransactionId = new TransactionId(transactionId);
        IdempotencyResult<TransactionResponse> result = idempotencyService.execute(
                new IdempotencyScope(
                        idempotencyKey,
                        service.getMachine(machineId).id(),
                        domainTransactionId,
                        IdempotencyOperation.INSERT_MONEY),
                request,
                HttpStatus.OK.value(),
                TransactionResponse.class,
                () -> {
                    service.insertMoney(machineId, domainTransactionId, request.denomination());
                    return TransactionResponse.from(service.getTransaction(machineId, domainTransactionId));
                });
        return response(result);
    }

    @PostMapping("/{transactionId}/selection")
    public PurchaseResponse selectProduct(
            @PathVariable String machineId,
            @PathVariable UUID transactionId,
            @Valid @RequestBody SelectProductRequest request) {
        return PurchaseResponse.from(service.selectProduct(
                machineId,
                new TransactionId(transactionId),
                SlotCode.of(request.slotCode())));
    }

    @PostMapping("/{transactionId}/refund")
    public ResponseEntity<RefundResponse> refund(
            @PathVariable String machineId,
            @PathVariable UUID transactionId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey) {
        TransactionId domainTransactionId = new TransactionId(transactionId);
        IdempotencyResult<RefundResponse> result = idempotencyService.execute(
                new IdempotencyScope(
                        idempotencyKey,
                        service.getMachine(machineId).id(),
                        domainTransactionId,
                        IdempotencyOperation.REFUND),
                java.util.Map.of(),
                HttpStatus.OK.value(),
                RefundResponse.class,
                () -> RefundResponse.from(service.refund(machineId, domainTransactionId)));
        return response(result);
    }

    private <T> ResponseEntity<T> response(IdempotencyResult<T> result) {
        return ResponseEntity.status(result.responseStatus())
                .header("Idempotency-Replayed", Boolean.toString(result.replayed()))
                .body(result.body());
    }
}
