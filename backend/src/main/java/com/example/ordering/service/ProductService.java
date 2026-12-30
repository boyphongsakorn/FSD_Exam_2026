package com.example.ordering.service;

import java.util.List;

import com.example.ordering.model.response.ProductResponse;

public interface ProductService {

    List<ProductResponse> getProducts();
}
