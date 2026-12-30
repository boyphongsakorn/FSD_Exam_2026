package com.example.ordering.repository.Impl;

import java.sql.PreparedStatement;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import com.example.ordering.entity.Order;
import com.example.ordering.repository.OrderRepository;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Repository
public class OrderRepositoryImpl implements OrderRepository {

    private static final String INSERT_ORDER_SQL = """
            INSERT INTO orders (product_id, quantity, unit_price, status)
            VALUES (?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public Order save(Order order) {
        KeyHolder keyHolder = new GeneratedKeyHolder();

        jdbcTemplate.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(INSERT_ORDER_SQL, new String[] { "id" });
            statement.setString(1, order.getProductId());
            statement.setInt(2, order.getQuantity());
            statement.setInt(3, order.getUnitPrice());
            statement.setString(4, order.getStatus().name());
            return statement;
        }, keyHolder);

        Number generatedId = keyHolder.getKey();
        if (generatedId == null) {
            throw new IllegalStateException("Failed to retrieve generated order id");
        }
        order.setId(generatedId.longValue());
        return order;
    }
}
