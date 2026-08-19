package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.vending.domain.model.VendingMachine;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public record MachineResponse(
        UUID id,
        String serialNumber,
        String status,
        long version,
        List<SlotResponse> slots,
        Map<Integer, Integer> cashInventory,
        TransactionResponse currentTransaction) {

    public static MachineResponse from(VendingMachine machine) {
        TreeMap<Integer, Integer> cash = new TreeMap<>();
        machine.cashInventory().quantities().forEach((denomination, quantity) ->
                cash.put(denomination.value(), quantity));
        return new MachineResponse(
                machine.id().value(),
                machine.serialNumber().value(),
                machine.status().name(),
                machine.version(),
                machine.slots().stream().map(SlotResponse::from).toList(),
                Map.copyOf(cash),
                machine.currentTransaction().map(TransactionResponse::from).orElse(null));
    }
}
