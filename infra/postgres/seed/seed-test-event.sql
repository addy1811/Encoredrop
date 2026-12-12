-- Manual test data for exercising the full checkout flow end-to-end.
-- Run this against the encoredrop_inventory database AFTER Flyway has
-- created the events/seats tables (i.e. after event-inventory-service
-- has started at least once).
--
-- Usage:
--   docker exec -it encoredrop-postgres psql -U encoredrop -d encoredrop_inventory \
--     -f /dev/stdin < infra/postgres/seed/seed-test-event.sql
--
-- Or, if you prefer copy-paste:
--   docker exec -it encoredrop-postgres psql -U encoredrop -d encoredrop_inventory
--   (then paste the contents below)

INSERT INTO events (id, organizer_id, name, venue, event_time, drop_time, status)
VALUES (
    '11111111-1111-1111-1111-111111111111',
    '00000000-0000-0000-0000-000000000000', -- fake organizer id, auth-service doesn't need to know about it for this test
    'Test Concert',
    'Test Arena',
    now() + interval '30 days',
    now(),
    'LIVE'
)
ON CONFLICT (id) DO NOTHING;

INSERT INTO seats (id, event_id, seat_label, price_cents, status)
VALUES
    ('22222222-2222-2222-2222-222222222221', '11111111-1111-1111-1111-111111111111', 'A-1', 5000, 'AVAILABLE'),
    ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'A-2', 5000, 'AVAILABLE'),
    ('22222222-2222-2222-2222-222222222223', '11111111-1111-1111-1111-111111111111', 'A-3', 5000, 'AVAILABLE')
ON CONFLICT (id) DO NOTHING;

-- Verify:
SELECT id, seat_label, status FROM seats WHERE event_id = '11111111-1111-1111-1111-111111111111';