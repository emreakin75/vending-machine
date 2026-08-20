package com.company.vendingmachine.vending.api;

import com.company.vendingmachine.product.api.request.CreateProductRequest;
import com.company.vendingmachine.product.api.response.ProductResponse;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.api.request.AssignSlotProductRequest;
import com.company.vendingmachine.vending.api.request.CreateSlotRequest;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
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

    @PostMapping("/machines/{machineId}/slots")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a new product slot")
    public MachineResponse createSlot(
            @PathVariable String machineId,
            @Valid @RequestBody CreateSlotRequest request) {
        ProductId productId = request.productId() == null ? null : new ProductId(request.productId());
        return MachineResponse.from(service.createSlot(
                machineId, SlotCode.of(request.code()), productId, request.quantity()));
    }

    @PutMapping("/machines/{machineId}/slots/{slotCode}/product")
    @Operation(summary = "Assign or replace a product in a slot")
    public MachineResponse assignSlotProduct(
            @PathVariable String machineId,
            @PathVariable String slotCode,
            @Valid @RequestBody AssignSlotProductRequest request) {
        return MachineResponse.from(service.assignProductToSlot(
                machineId,
                SlotCode.of(slotCode),
                new ProductId(request.productId()),
                request.quantity()));
    }

    @DeleteMapping("/machines/{machineId}/slots/{slotCode}/product")
    @Operation(summary = "Clear the product and stock from a slot")
    public MachineResponse clearSlotProduct(
            @PathVariable String machineId,
            @PathVariable String slotCode) {
        return MachineResponse.from(service.clearSlotProduct(machineId, SlotCode.of(slotCode)));
    }

    @DeleteMapping("/machines/{machineId}/slots/{slotCode}")
    @Operation(summary = "Delete a slot")
    public MachineResponse deleteSlot(
            @PathVariable String machineId,
            @PathVariable String slotCode) {
        return MachineResponse.from(service.removeSlot(machineId, SlotCode.of(slotCode)));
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
