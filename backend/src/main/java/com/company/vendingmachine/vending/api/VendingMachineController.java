package com.company.vendingmachine.vending.api;

import com.company.vendingmachine.vending.api.response.AvailableProductResponse;
import com.company.vendingmachine.vending.api.response.MachineResponse;
import com.company.vendingmachine.vending.application.VendingMachineApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/machines")
@Tag(name = "Vending Machines")
public class VendingMachineController {

    private final VendingMachineApplicationService service;

    public VendingMachineController(VendingMachineApplicationService service) {
        this.service = service;
    }

    @GetMapping("/{machineId}")
    @Operation(summary = "Get vending machine state", description = "Accepts a UUID or serial number such as VM-001.")
    public MachineResponse getMachine(
            @Parameter(example = "VM-001") @PathVariable String machineId) {
        return MachineResponse.from(service.getMachine(machineId));
    }

    @GetMapping("/{machineId}/products")
    @Operation(summary = "List products assigned to machine slots")
    public List<AvailableProductResponse> getProducts(
            @Parameter(example = "VM-001") @PathVariable String machineId) {
        return service.getAvailableProducts(machineId).stream()
                .map(AvailableProductResponse::from)
                .toList();
    }
}
