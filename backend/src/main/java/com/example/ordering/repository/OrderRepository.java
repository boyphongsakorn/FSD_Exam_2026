package com.example.ordering.repository;

import com.example.ordering.entity.Order;

public interface OrderRepository {

    Order save(Order order);
}
