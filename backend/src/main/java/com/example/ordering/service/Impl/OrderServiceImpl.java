package com.example.ordering.service.Impl;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ordering.constants.OrderStatus;
import com.example.ordering.entity.Order;
import com.example.ordering.entity.Product;
import com.example.ordering.exception.InsufficientStockException;
import com.example.ordering.exception.InvalidOrderException;
import com.example.ordering.exception.ProductNotFoundException;
import com.example.ordering.model.request.CreateOrderRequest;
import com.example.ordering.model.response.OrderResponse;
import com.example.ordering.repository.OrderRepository;
import com.example.ordering.repository.ProductRepository;
import com.example.ordering.service.OrderService;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Service
public class OrderServiceImpl implements OrderService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    /**
     * Creates an order and reserves stock in one database transaction.
     * Any failure (including an insert failure after stock was deducted) rolls back both writes.
     */
    @Override
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        validate(request);

        String productId = request.getProductId();
        int quantity = request.getQuantity();

        // Price always comes from the server-side product record.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        int updated = productRepository.decrementStockIfAvailable(productId, quantity);
        if (updated == 0) {
            // The product exists, so a failed conditional update means stock is insufficient.
            throw new InsufficientStockException(productId);
        }

        Order order = new Order(null, productId, quantity, product.getPrice(), OrderStatus.COMPLETED, null);
        Order saved = orderRepository.save(order);

        long totalAmount = (long) product.getPrice() * quantity;
        return new OrderResponse(saved.getId(), productId, quantity, totalAmount);
    }

    private void validate(CreateOrderRequest request) {
        if (request == null) {
            throw new InvalidOrderException("Request body is required");
        }
        if (request.getProductId() == null || request.getProductId().isBlank()) {
            throw new InvalidOrderException("productId is required");
        }
        if (request.getQuantity() == null || request.getQuantity() <= 0) {
            throw new InvalidOrderException("quantity must be greater than 0");
        }
    }
}
