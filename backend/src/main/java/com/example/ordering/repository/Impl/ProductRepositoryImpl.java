package com.example.ordering.repository.Impl;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import com.example.ordering.entity.Product;
import com.example.ordering.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Repository
public class ProductRepositoryImpl implements ProductRepository {

    private static final RowMapper<Product> PRODUCT_ROW_MAPPER = (rs, rowNum) -> new Product(
            rs.getString("id"),
            rs.getString("name"),
            rs.getInt("price"),
            rs.getInt("stock"));

    private static final String FIND_ALL_SQL = """
            SELECT id, name, price, stock
              FROM products
             ORDER BY id ASC
            """;

    private static final String FIND_BY_ID_SQL = """
            SELECT id, name, price, stock
              FROM products
             WHERE id = ?
            """;

    private static final String DECREMENT_STOCK_SQL = """
            UPDATE products
               SET stock = stock - ?
             WHERE id = ?
               AND stock >= ?
            """;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public List<Product> findAll() {
        return jdbcTemplate.query(FIND_ALL_SQL, PRODUCT_ROW_MAPPER);
    }

    @Override
    public Optional<Product> findById(String productId) {
        return jdbcTemplate.query(FIND_BY_ID_SQL, PRODUCT_ROW_MAPPER, productId)
                .stream()
                .findFirst();
    }

    @Override
    public int decrementStockIfAvailable(String productId, int quantity) {
        return jdbcTemplate.update(DECREMENT_STOCK_SQL, quantity, productId, quantity);
    }
}
