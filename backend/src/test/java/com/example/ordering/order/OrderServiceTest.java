package com.example.ordering.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.ordering.entity.Order;
import com.example.ordering.entity.Product;
import com.example.ordering.exception.InsufficientStockException;
import com.example.ordering.exception.InvalidOrderException;
import com.example.ordering.exception.ProductNotFoundException;
import com.example.ordering.model.request.CreateOrderRequest;
import com.example.ordering.repository.OrderRepository;
import com.example.ordering.repository.ProductRepository;
import com.example.ordering.service.Impl.OrderServiceImpl;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderRepository orderRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    void createOrder_whenStockIsInsufficient_throwsConflictAndDoesNotSaveOrder() {
        when(productRepository.findById("P003"))
                .thenReturn(Optional.of(new Product("P003", "Monitor", 5500, 2)));
        when(productRepository.decrementStockIfAvailable("P003", 3)).thenReturn(0);

        org.junit.jupiter.api.Assertions.assertThrows(
                InsufficientStockException.class,
                () -> orderService.createOrder(new CreateOrderRequest("P003", 3)));

        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void createOrder_whenProductDoesNotExist_throwsNotFound() {
        when(productRepository.findById("P999")).thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                ProductNotFoundException.class,
                () -> orderService.createOrder(new CreateOrderRequest("P999", 1)));

        verify(productRepository, never()).decrementStockIfAvailable(any(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void createOrder_whenQuantityIsNotPositive_throwsInvalidOrder() {
        org.junit.jupiter.api.Assertions.assertThrows(
                InvalidOrderException.class,
                () -> orderService.createOrder(new CreateOrderRequest("P001", 0)));

        assertThat(org.mockito.Mockito.mockingDetails(productRepository).getInvocations()).isEmpty();
    }
}
