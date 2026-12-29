-- Product sales report: only COMPLETED orders, highest sales first.
SELECT
    p.name AS product_name,
    SUM(o.quantity) AS total_quantity_sold,
    SUM(o.quantity * o.unit_price) AS total_sales_amount
FROM orders o
JOIN products p ON p.id = o.product_id
WHERE o.status = 'COMPLETED'
GROUP BY p.id, p.name
ORDER BY total_sales_amount DESC;
