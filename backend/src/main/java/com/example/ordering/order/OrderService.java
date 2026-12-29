package com.example.ordering.order;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.ordering.product.Product;
import com.example.ordering.product.ProductRepository;

@Service
public class OrderService {

    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    public OrderService(ProductRepository productRepository, OrderRepository orderRepository) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    /**
     * Creates an order and reserves stock in one database transaction.
     * Any failure (including an insert failure after stock was deducted) rolls back both writes.
     */
    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request) {
        validate(request);

        String productId = request.productId();
        int quantity = request.quantity();

        // Price always comes from the server-side product record.
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        int updated = productRepository.decrementStockIfAvailable(productId, quantity);
        if (updated == 0) {
            // The product exists, so a failed conditional update means stock is insufficient.
            throw new InsufficientStockException(productId);
        }

        Order order = new Order(productId, quantity, product.getPrice(), OrderStatus.COMPLETED);
        // Flush now so a database error surfaces inside this transaction and triggers rollback.
        Order saved = orderRepository.saveAndFlush(order);

        long totalAmount = (long) product.getPrice() * quantity;
        return new OrderResponse(saved.getId(), productId, quantity, totalAmount);
    }

    private void validate(CreateOrderRequest request) {
        if (request == null) {
            throw new InvalidOrderException("Request body is required");
        }
        if (request.productId() == null || request.productId().isBlank()) {
            throw new InvalidOrderException("productId is required");
        }
        if (request.quantity() == null || request.quantity() <= 0) {
            throw new InvalidOrderException("quantity must be greater than 0");
        }
    }
}
