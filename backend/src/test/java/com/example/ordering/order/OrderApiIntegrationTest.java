package com.example.ordering.order;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.example.ordering.model.response.ProductResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class OrderApiIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeEach
    void resetDatabase() {
        jdbcTemplate.update("DELETE FROM orders");
        jdbcTemplate.update("UPDATE products SET stock = ? WHERE id = ?", 10, "P001");
        jdbcTemplate.update("UPDATE products SET stock = ? WHERE id = ?", 20, "P002");
        jdbcTemplate.update("UPDATE products SET stock = ? WHERE id = ?", 5, "P003");
        jdbcTemplate.update("UPDATE products SET stock = ? WHERE id = ?", 0, "P004");
    }

    @Test
    void getProducts_returnsAllSeededProducts() {
        ResponseEntity<ProductResponse[]> response =
                restTemplate.getForEntity("/api/products", ProductResponse[].class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<ProductResponse> products = Arrays.asList(response.getBody());
        assertThat(products).containsExactly(
                new ProductResponse("P001", "Keyboard", 1200, 10),
                new ProductResponse("P002", "Mouse", 500, 20),
                new ProductResponse("P003", "Monitor", 5500, 5),
                new ProductResponse("P004", "Headphone", 2000, 0));
    }

    @Test
    void createOrder_returns201DeductsStockAndPersistsCompletedOrder() throws Exception {
        ResponseEntity<String> response = postRaw("""
                {"productId":"P001","quantity":2}
                """);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("orderId").asLong()).isPositive();
        assertThat(body.get("productId").asText()).isEqualTo("P001");
        assertThat(body.get("quantity").asInt()).isEqualTo(2);
        assertThat(body.get("totalAmount").asLong()).isEqualTo(2400L);

        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?", Integer.class, "P001");
        assertThat(stock).isEqualTo(8);

        Map<String, Object> order = jdbcTemplate.queryForMap(
                "SELECT product_id, quantity, unit_price, status, created_at FROM orders WHERE id = ?",
                body.get("orderId").asLong());
        assertThat(order.get("PRODUCT_ID")).isEqualTo("P001");
        assertThat(((Number) order.get("QUANTITY")).intValue()).isEqualTo(2);
        assertThat(((Number) order.get("UNIT_PRICE")).intValue()).isEqualTo(1200);
        assertThat(order.get("STATUS")).isEqualTo("COMPLETED");
        assertThat(order.get("CREATED_AT")).isNotNull();
    }

    @Test
    void createOrder_usesServerPriceAndIgnoresAnyClientPrice() throws Exception {
        ResponseEntity<String> response = postRaw("""
                {"productId":"P002","quantity":3,"price":1,"totalAmount":1}
                """);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode body = objectMapper.readTree(response.getBody());
        assertThat(body.get("totalAmount").asLong()).isEqualTo(1500L);

        Integer unitPrice = jdbcTemplate.queryForObject(
                "SELECT unit_price FROM orders WHERE id = ?", Integer.class, body.get("orderId").asLong());
        assertThat(unitPrice).isEqualTo(500);
    }

    @Test
    void createOrder_withInvalidpayloads_returns400() {
        List<String> invalidBodies = List.of(
                "{}",
                "{\"productId\":\"P001\"}",
                "{\"productId\":\"\",\"quantity\":1}",
                "{\"productId\":\"P001\",\"quantity\":0}",
                "{\"productId\":\"P001\",\"quantity\":-2}",
                "{\"productId\":\"P001\",\"quantity\":1.5}",
                "{\"productId\":\"P001\",\"quantity\":\"two\"}",
                "{\"productId\":\"P001\",\"quantity\":\"2\"}",
                "not-json");

        for (String body : invalidBodies) {
            ResponseEntity<String> response = postRaw(body);
            assertThat(response.getStatusCode())
                    .as("payload %s", body)
                    .isEqualTo(HttpStatus.BAD_REQUEST);
        }

        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?", Integer.class, "P001");
        assertThat(stock).isEqualTo(10);
    }

    @Test
    void createOrder_forUnknownProduct_returns404() throws Exception {
        ResponseEntity<String> response = postRaw("""
                {"productId":"P999","quantity":1}
                """);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(objectMapper.readTree(response.getBody()).get("title").asText())
                .isEqualTo("Product not found");
    }

    @Test
    void createOrder_whenStockIsInsufficient_returns409AndDoesNotCreateOrder() throws Exception {
        ResponseEntity<String> response = postRaw("""
                {"productId":"P004","quantity":1}
                """);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(objectMapper.readTree(response.getBody()).get("title").asText())
                .isEqualTo("Insufficient stock");

        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?", Integer.class, "P004");
        assertThat(stock).isZero();
        Integer orders = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class);
        assertThat(orders).isZero();
    }

    @Test
    void createOrder_forExactAvailableStock_succeedsThenNextOrderReturns409() throws Exception {
        ResponseEntity<String> first = postRaw("""
                {"productId":"P003","quantity":5}
                """);
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        ResponseEntity<String> second = postRaw("""
                {"productId":"P003","quantity":1}
                """);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        Integer stock = jdbcTemplate.queryForObject(
                "SELECT stock FROM products WHERE id = ?", Integer.class, "P003");
        assertThat(stock).isZero();
        Integer orders = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM orders", Integer.class);
        assertThat(orders).isEqualTo(1);
    }

    private ResponseEntity<String> postRaw(String json) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.postForEntity("/api/orders", new HttpEntity<>(json, headers), String.class);
    }
}
