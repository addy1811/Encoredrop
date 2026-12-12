-- Who is buying a seat (recorded when it is held) and when it was sold, for the organizer's sales log.
-- Both stay NULL for seats that were pre-sold when the event was created.
ALTER TABLE seats
    ADD COLUMN buyer_user_id UUID,
    ADD COLUMN sold_at TIMESTAMPTZ;