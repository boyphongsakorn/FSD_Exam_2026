package com.example.ordering.repository;

import java.util.List;
import java.util.Optional;

import com.example.ordering.entity.Product;

public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(String productId);

    int decrementStockIfAvailable(String productId, int quantity);
}
