package com.example.ordering.service;

import com.example.ordering.model.request.CreateOrderRequest;
import com.example.ordering.model.response.OrderResponse;

public interface OrderService {

    OrderResponse createOrder(CreateOrderRequest request);
}
