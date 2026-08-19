package com.company.vendingmachine.vending.api;

import com.company.vendingmachine.vending.api.response.AvailableProductResponse;
import com.company.vendingmachine.vending.api.response.MachineResponse;
import com.company.vendingmachine.vending.application.VendingMachineApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/machines")
public class VendingMachineController {

    private final VendingMachineApplicationService service;

    public VendingMachineController(VendingMachineApplicationService service) {
        this.service = service;
    }

    @GetMapping("/{machineId}")
    public MachineResponse getMachine(@PathVariable String machineId) {
        return MachineResponse.from(service.getMachine(machineId));
    }

    @GetMapping("/{machineId}/products")
    public List<AvailableProductResponse> getProducts(@PathVariable String machineId) {
        return service.getAvailableProducts(machineId).stream()
                .map(AvailableProductResponse::from)
                .toList();
    }
}
