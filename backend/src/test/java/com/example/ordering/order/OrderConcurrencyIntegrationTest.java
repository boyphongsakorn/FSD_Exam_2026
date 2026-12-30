package com.example.ordering.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.ordering.exception.InsufficientStockException;
import com.example.ordering.model.request.CreateOrderRequest;
import com.example.ordering.service.OrderService;

@SpringBootTest
@ActiveProfiles("test")
class OrderConcurrencyIntegrationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.update("DELETE FROM orders");
        jdbcTemplate.update("UPDATE products SET stock = ? WHERE id = ?", 5, "P003");
    }

    @Test
    void concurrentOrders_neverOversellStock() throws Exception {
        int attempts = 12;
        int initialStock = 5;
        ExecutorService executor = Executors.newFixedThreadPool(attempts);
        CountDownLatch ready = new CountDownLatch(attempts);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < attempts; i++) {
            futures.add(executor.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    orderService.createOrder(new CreateOrderRequest("P003", 1));
                    return true;
                } catch (InsufficientStockException ex) {
                    return false;
                }
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int successes = 0;
        int conflicts = 0;
        for (Future<Boolean> future : futures) {
            if (future.get(15, TimeUnit.SECONDS)) {
                successes++;
            } else {
                conflicts++;
            }
        }
        executor.shutdownNow();

        assertThat(successes).isEqualTo(initialStock);
        assertThat(conflicts).isEqualTo(attempts - initialStock);

        Integer remainingStock = jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?", Integer.class, "P003");
        assertThat(remainingStock).isZero();

        Integer orderCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class);
        assertThat(orderCount).isEqualTo(initialStock);

        Integer totalQuantity = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantity), 0) FROM orders WHERE product_id = ?", Integer.class, "P003");
        assertThat(totalQuantity).isEqualTo(initialStock);
    }
}
