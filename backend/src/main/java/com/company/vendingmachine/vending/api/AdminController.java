package com.company.vendingmachine.vending.api;

import com.company.vendingmachine.product.api.request.CreateProductRequest;
import com.company.vendingmachine.product.api.response.ProductResponse;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.api.request.RefillCashRequest;
import com.company.vendingmachine.vending.api.request.RefillSlotRequest;
import com.company.vendingmachine.vending.api.response.MachineResponse;
import com.company.vendingmachine.vending.api.response.OutboxResponse;
import com.company.vendingmachine.vending.api.response.PurchaseRecordResponse;
import com.company.vendingmachine.vending.application.VendingMachineApplicationService;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@Tag(name = "Admin")
public class AdminController {

    private final VendingMachineApplicationService service;

    public AdminController(VendingMachineApplicationService service) {
        this.service = service;
    }

    @GetMapping("/machines")
    @Operation(summary = "List vending machines and inventory")
    public List<MachineResponse> machines() {
        return service.getMachines().stream().map(MachineResponse::from).toList();
    }

    @PostMapping("/machines/{machineId}/slots/{slotCode}/refill")
    @Operation(summary = "Refill a product slot")
    public MachineResponse refillSlot(
            @PathVariable String machineId,
            @PathVariable String slotCode,
            @Valid @RequestBody RefillSlotRequest request) {
        return MachineResponse.from(service.refillSlot(
                machineId, SlotCode.of(slotCode), request.amount()));
    }

    @PostMapping("/machines/{machineId}/cash/refill")
    @Operation(summary = "Refill machine cash inventory")
    public MachineResponse refillCash(
            @PathVariable String machineId,
            @Valid @RequestBody RefillCashRequest request) {
        return MachineResponse.from(service.refillCash(
                machineId,
                Denomination.fromValue(request.denomination()),
                request.amount()));
    }

    @GetMapping("/products")
    @Operation(summary = "List product catalog")
    public List<ProductResponse> products() {
        return service.getProducts().stream().map(ProductResponse::from).toList();
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an active product")
    public ProductResponse createProduct(@Valid @RequestBody CreateProductRequest request) {
        return ProductResponse.from(service.createProduct(request.name(), Money.of(request.price())));
    }

    @GetMapping("/machines/{machineId}/purchases")
    @Operation(summary = "List immutable purchase records for a machine")
    public List<PurchaseRecordResponse> purchases(
            @Parameter(example = "VM-001") @PathVariable String machineId) {
        return service.getPurchases(machineId).stream().map(PurchaseRecordResponse::from).toList();
    }

    @GetMapping("/outbox")
    @Operation(summary = "Inspect transactional outbox messages")
    public List<OutboxResponse> outbox() {
        return service.getOutboxMessages().stream().map(OutboxResponse::from).toList();
    }
}
