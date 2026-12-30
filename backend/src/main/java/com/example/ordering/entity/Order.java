package com.example.ordering.entity;

import java.time.Instant;

import com.example.ordering.constants.OrderStatus;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    private Long id;
    private String productId;
    private Integer quantity;
    private Integer unitPrice;
    private OrderStatus status;
    private Instant createdAt;
}
