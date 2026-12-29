package com.example.ordering.order;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String productId) {
        super("Insufficient stock for product: " + productId);
    }
}
