CREATE TABLE orders (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key    VARCHAR(100) NOT NULL UNIQUE, 
    user_id            UUID NOT NULL,
    event_id           UUID NOT NULL,
    seat_id            UUID NOT NULL,
    hold_id            UUID NOT NULL,
    amount_cents       BIGINT NOT NULL,
    status             VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    -- PENDING -> AWAITING_PAYMENT -> CONFIRMED
    --                             -> PAYMENT_FAILED -> COMPENSATED (seat released)
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_orders_user ON orders(user_id);
CREATE INDEX idx_orders_status ON orders(status);