INSERT INTO products (id, name, price, stock)
SELECT 'P001', 'Keyboard', 1200, 10
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 'P001');

INSERT INTO products (id, name, price, stock)
SELECT 'P002', 'Mouse', 500, 20
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 'P002');

INSERT INTO products (id, name, price, stock)
SELECT 'P003', 'Monitor', 5500, 5
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 'P003');

INSERT INTO products (id, name, price, stock)
SELECT 'P004', 'Headphone', 2000, 0
WHERE NOT EXISTS (SELECT 1 FROM products WHERE id = 'P004');
