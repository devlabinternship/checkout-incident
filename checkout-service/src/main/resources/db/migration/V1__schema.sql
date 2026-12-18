CREATE TABLE products (
    sku   TEXT PRIMARY KEY,
    name  TEXT           NOT NULL,
    price NUMERIC(10, 2) NOT NULL CHECK (price >= 0)
);

CREATE TABLE carts (
    id             UUID PRIMARY KEY,
    customer_email TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE cart_items (
    id       BIGSERIAL PRIMARY KEY,
    cart_id  UUID NOT NULL REFERENCES carts (id),
    sku      TEXT NOT NULL REFERENCES products (sku),
    quantity INT  NOT NULL CHECK (quantity > 0)
);
CREATE INDEX idx_cart_items_cart ON cart_items (cart_id);

CREATE TABLE orders (
    id                BIGSERIAL PRIMARY KEY,
    cart_id           UUID           NOT NULL REFERENCES carts (id),
    customer_email    TEXT           NOT NULL,
    total             NUMERIC(12, 2) NOT NULL,
    status            TEXT           NOT NULL CHECK (status IN ('PENDING', 'PAID', 'DECLINED', 'FAILED')),
    payment_reference TEXT,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT now()
);

CREATE TABLE payment_declines (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT      NOT NULL REFERENCES orders (id),
    decline_code TEXT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE provider_incidents (
    id          BIGSERIAL PRIMARY KEY,
    order_id    BIGINT      NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    reason      TEXT        NOT NULL
);
