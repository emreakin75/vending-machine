package com.company.vendingmachine.product.infrastructure.persistence;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.product.domain.repository.ProductRepository;
import com.company.vendingmachine.shared.domain.model.Money;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public class JpaProductRepositoryAdapter implements ProductRepository {

    private final SpringDataProductRepository repository;

    public JpaProductRepositoryAdapter(SpringDataProductRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Product> findById(ProductId id) {
        return repository.findById(id.value()).map(this::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findAll() {
        return repository.findAll().stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional
    public Product save(Product product) {
        Instant now = Instant.now();
        Instant createdAt = repository.findById(product.id().value())
                .map(ProductJpaEntity::createdAt)
                .orElse(now);
        ProductJpaEntity saved = repository.save(new ProductJpaEntity(
                product.id().value(),
                product.name(),
                product.price().amount(),
                product.isActive(),
                createdAt,
                now));
        return toDomain(saved);
    }

    private Product toDomain(ProductJpaEntity entity) {
        return new Product(
                new ProductId(entity.id()),
                entity.name(),
                Money.of(entity.price()),
                entity.active());
    }
}
