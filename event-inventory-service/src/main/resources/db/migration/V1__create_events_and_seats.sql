CREATE TABLE events (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id    UUID NOT NULL,
    name            VARCHAR(255) NOT NULL,
    venue           VARCHAR(255) NOT NULL,
    event_time      TIMESTAMPTZ NOT NULL,
    drop_time       TIMESTAMPTZ NOT NULL,   -- when tickets go on sale
    status          VARCHAR(20) NOT NULL DEFAULT 'SCHEDULED', -- SCHEDULED | LIVE | SOLD_OUT | CLOSED
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE seats (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id        UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
    seat_label      VARCHAR(20) NOT NULL,      -- e.g. A-12
    price_cents     BIGINT NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE', -- AVAILABLE | HELD | SOLD
    version         BIGINT NOT NULL DEFAULT 0,  -- optimistic locking, belt-and-suspenders with Redis lock
    held_by_order_id UUID,
    hold_expires_at TIMESTAMPTZ,
    UNIQUE (event_id, seat_label)
);

CREATE INDEX idx_seats_event_status ON seats(event_id, status);
