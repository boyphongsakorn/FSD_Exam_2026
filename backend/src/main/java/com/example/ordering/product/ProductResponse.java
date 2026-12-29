package com.example.ordering.product;

public record ProductResponse(String id, String name, int price, int stock) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getPrice(),
                product.getStock());
    }
}
