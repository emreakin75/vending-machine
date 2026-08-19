package com.company.vendingmachine.vending.api;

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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/machines/{machineId}/transactions")
public class TransactionController {

    private final VendingMachineApplicationService service;

    public TransactionController(VendingMachineApplicationService service) {
        this.service = service;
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
    public TransactionResponse insertMoney(
            @PathVariable String machineId,
            @PathVariable UUID transactionId,
            @Valid @RequestBody InsertMoneyRequest request) {
        service.insertMoney(machineId, new TransactionId(transactionId), request.denomination());
        return TransactionResponse.from(service.getTransaction(machineId, new TransactionId(transactionId)));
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
    public RefundResponse refund(
            @PathVariable String machineId,
            @PathVariable UUID transactionId) {
        return RefundResponse.from(service.refund(machineId, new TransactionId(transactionId)));
    }
}
