package com.company.vendingmachine.vending.domain.repository;

import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.PurchaseRecord;
import com.company.vendingmachine.vending.domain.model.TransactionId;

import java.util.List;
import java.util.Optional;

public interface PurchaseRepository {

    PurchaseRecord save(PurchaseRecord purchase);

    Optional<PurchaseRecord> findByTransactionId(TransactionId transactionId);

    List<PurchaseRecord> findByMachineId(MachineId machineId);
}
