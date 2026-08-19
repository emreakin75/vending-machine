package com.company.vendingmachine.vending.infrastructure.persistence;

import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.repository.VendingMachineRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaVendingMachineRepositoryAdapter implements VendingMachineRepository {

    private final SpringDataVendingMachineRepository repository;

    public JpaVendingMachineRepositoryAdapter(SpringDataVendingMachineRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VendingMachine> findById(MachineId id) {
        return repository.findById(id.value()).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VendingMachine> findBySerialNumber(String serialNumber) {
        return repository.findBySerialNumberIgnoreCase(serialNumber).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VendingMachine> findAll() {
        return repository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public VendingMachine save(VendingMachine machine) {
        Instant now = Instant.now();
        Instant createdAt = repository.findById(machine.id().value())
                .map(VendingMachineJpaEntity::createdAt)
                .orElse(now);
        VendingMachineJpaEntity saved = repository.saveAndFlush(
                VendingMachineJpaEntity.from(machine.snapshot(), createdAt, now));
        return toDomain(saved);
    }

    private VendingMachine toDomain(VendingMachineJpaEntity entity) {
        return VendingMachine.restore(entity.toSnapshot());
    }
}
