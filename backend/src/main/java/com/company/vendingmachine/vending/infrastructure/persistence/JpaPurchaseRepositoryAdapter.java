package com.company.vendingmachine.vending.infrastructure.persistence;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.PurchaseRecord;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.repository.PurchaseRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class JpaPurchaseRepositoryAdapter implements PurchaseRepository {

    private final SpringDataPurchaseRepository repository;

    public JpaPurchaseRepositoryAdapter(SpringDataPurchaseRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public PurchaseRecord save(PurchaseRecord purchase) {
        return toDomain(repository.save(new PurchaseJpaEntity(
                purchase.id(),
                purchase.transactionId().value(),
                purchase.machineId().value(),
                purchase.productId().value(),
                purchase.productNameSnapshot(),
                purchase.unitPrice().amount(),
                purchase.changeAmount().amount(),
                purchase.createdAt())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PurchaseRecord> findByTransactionId(TransactionId transactionId) {
        return repository.findByTransactionId(transactionId.value()).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchaseRecord> findByMachineId(MachineId machineId) {
        return repository.findByMachineIdOrderByCreatedAtDesc(machineId.value()).stream()
                .map(this::toDomain)
                .toList();
    }

    private PurchaseRecord toDomain(PurchaseJpaEntity entity) {
        return new PurchaseRecord(
                entity.id(),
                new TransactionId(entity.transactionId()),
                new MachineId(entity.machineId()),
                new ProductId(entity.productId()),
                entity.productNameSnapshot(),
                Money.of(entity.unitPrice()),
                Money.of(entity.changeAmount()),
                entity.createdAt());
    }
}
