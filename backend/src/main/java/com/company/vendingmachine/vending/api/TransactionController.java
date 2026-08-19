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
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Transactions")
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
    @Operation(summary = "Start a customer transaction")
    @ApiResponse(responseCode = "201", description = "Transaction started")
    public TransactionResponse start(
            @Parameter(example = "VM-001") @PathVariable String machineId) {
        return TransactionResponse.from(service.startTransaction(machineId));
    }

    @GetMapping("/{transactionId}")
    @Operation(summary = "Get current transaction state")
    public TransactionResponse get(
            @PathVariable String machineId,
            @PathVariable UUID transactionId) {
        return TransactionResponse.from(service.getTransaction(machineId, new TransactionId(transactionId)));
    }

    @PostMapping("/{transactionId}/money")
    @Operation(
            summary = "Insert a supported denomination",
            description = "Supported logical-unit denominations are 5, 10, 20, 50, and 100.",
            parameters = @Parameter(
                    name = "Idempotency-Key",
                    in = ParameterIn.HEADER,
                    required = true,
                    example = "f27a664b-dbc6-4d5d-981e-82bd16d279bb",
                    description = "Retry the same request safely with the same UUID."),
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @io.swagger.v3.oas.annotations.media.Content(
                    examples = @ExampleObject(value = "{\"denomination\":20}"))))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Money accepted or prior response replayed"),
            @ApiResponse(responseCode = "400", description = "Invalid denomination or request"),
            @ApiResponse(responseCode = "409", description = "Idempotency key reused with different content")
    })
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
    @Operation(
            summary = "Select and purchase a product",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @io.swagger.v3.oas.annotations.media.Content(
                    examples = @ExampleObject(value = "{\"slotCode\":\"A1\"}"))))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product dispensed and change calculated"),
            @ApiResponse(responseCode = "409", description = "Business or concurrent modification conflict")
    })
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
    @Operation(
            summary = "Refund the active transaction",
            parameters = @Parameter(
                    name = "Idempotency-Key",
                    in = ParameterIn.HEADER,
                    required = true,
                    example = "1c7d3f55-2404-4862-8614-c27f8c7fb921",
                    description = "Retry the refund safely with the same UUID."))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Exact inserted denominations returned"),
            @ApiResponse(responseCode = "409", description = "Invalid transaction state or idempotency conflict")
    })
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
