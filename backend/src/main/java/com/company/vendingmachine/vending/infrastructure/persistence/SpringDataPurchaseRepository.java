package com.company.vendingmachine.vending.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpringDataPurchaseRepository extends JpaRepository<PurchaseJpaEntity, UUID> {

    Optional<PurchaseJpaEntity> findByTransactionId(UUID transactionId);

    List<PurchaseJpaEntity> findByMachineIdOrderByCreatedAtDesc(UUID machineId);
}
