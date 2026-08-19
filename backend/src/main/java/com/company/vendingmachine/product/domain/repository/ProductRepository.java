package com.company.vendingmachine.product.domain.repository;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.product.domain.model.ProductId;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {

    Optional<Product> findById(ProductId id);

    List<Product> findAll();

    Product save(Product product);
}
