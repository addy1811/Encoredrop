CREATE TABLE payments (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id             UUID         NOT NULL,
    user_id              UUID         NOT NULL,
    razorpay_order_id    VARCHAR(100) NOT NULL UNIQUE,
    razorpay_payment_id  VARCHAR(100) UNIQUE,
    amount_paise         BIGINT       NOT NULL,
    currency             VARCHAR(3)   NOT NULL,
    status               VARCHAR(20)  NOT NULL DEFAULT 'CREATED',
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- At most one open payment attempt per order...
CREATE UNIQUE INDEX ux_payments_order_active ON payments(order_id) WHERE status = 'CREATED';
-- ...and at most one successful payment per order.
CREATE UNIQUE INDEX ux_payments_order_paid ON payments(order_id) WHERE status IN ('CAPTURED', 'SETTLED');
CREATE INDEX idx_payments_status ON payments(status, updated_at);

-- Razorpay retries webhooks; each event id is processed once.
CREATE TABLE webhook_events (
    event_id     VARCHAR(100) PRIMARY KEY,
    event_type   VARCHAR(100) NOT NULL,
    received_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    topic        VARCHAR(200) NOT NULL,
    message_key  VARCHAR(100) NOT NULL,
    event_type   VARCHAR(50)  NOT NULL,
    payload      VARCHAR(4000) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    sent_at      TIMESTAMPTZ
);
CREATE INDEX idx_outbox_unsent ON outbox_events(created_at) WHERE sent_at IS NULL;