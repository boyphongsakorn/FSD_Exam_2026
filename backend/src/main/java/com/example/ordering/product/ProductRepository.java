package com.example.ordering.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, String> {

    /**
     * Atomically reserves stock only when enough is available.
     * The UPDATE takes a row lock, so concurrent callers are serialized by the database
     * and stock can never become negative.
     *
     * @return 1 when stock was deducted, 0 when the product does not exist or stock is insufficient
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Product p
               SET p.stock = p.stock - :quantity
             WHERE p.id = :productId
               AND p.stock >= :quantity
            """)
    int decrementStockIfAvailable(@Param("productId") String productId, @Param("quantity") int quantity);
}
