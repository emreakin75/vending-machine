package com.company.vendingmachine.vending.domain.repository;

import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.VendingMachine;

import java.util.List;
import java.util.Optional;

public interface VendingMachineRepository {

    Optional<VendingMachine> findById(MachineId id);

    Optional<VendingMachine> findBySerialNumber(String serialNumber);

    List<VendingMachine> findAll();

    VendingMachine save(VendingMachine machine);
}
