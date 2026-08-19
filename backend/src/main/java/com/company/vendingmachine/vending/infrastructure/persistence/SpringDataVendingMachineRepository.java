package com.company.vendingmachine.vending.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface SpringDataVendingMachineRepository extends JpaRepository<VendingMachineJpaEntity, UUID> {

    Optional<VendingMachineJpaEntity> findBySerialNumberIgnoreCase(String serialNumber);
}
