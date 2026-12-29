package com.example.ordering.order;

public record OrderResponse(Long orderId, String productId, int quantity, long totalAmount) {
}
