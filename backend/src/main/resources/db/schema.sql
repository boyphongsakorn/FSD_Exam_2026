CREATE TABLE IF NOT EXISTS products (
    id    VARCHAR(20)  PRIMARY KEY,
    name  VARCHAR(120) NOT NULL,
    price INTEGER      NOT NULL CHECK (price >= 0),
    stock INTEGER      NOT NULL CHECK (stock >= 0)
);

CREATE TABLE IF NOT EXISTS orders (
    id          BIGSERIAL    PRIMARY KEY,
    product_id  VARCHAR(20)  NOT NULL,
    quantity    INTEGER      NOT NULL CHECK (quantity > 0),
    unit_price  INTEGER      NOT NULL CHECK (unit_price >= 0),
    status      VARCHAR(20)  NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_orders_product FOREIGN KEY (product_id) REFERENCES products (id)
);

-- Supports product sales reports and avoids a full scan when checking a product's orders.
CREATE INDEX IF NOT EXISTS idx_orders_product_id ON orders (product_id);
