package com.encoredrop.inventory.kafka;

import com.encoredrop.inventory.security.EventSigner;
import com.encoredrop.inventory.service.SeatStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderResultConsumerTest {

    private static final String SECRET = "o".repeat(40);

    @Mock SeatStatusService seatStatusService;

    private OrderResultConsumer consumer;
    private final UUID orderId = UUID.randomUUID();
    private final UUID seatId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final UUID holdId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        consumer = new OrderResultConsumer(seatStatusService, SECRET);
    }

    @Test
    void forgedOrderConfirmedCannotMarkASeatSold() {
        consumer.onOrderConfirmed(new OrderConfirmedEvent(orderId, seatId, eventId, holdId, "forged"));

        verifyNoInteractions(seatStatusService);
    }

    @Test
    void missingSignatureIsRejected() {
        consumer.onOrderConfirmed(new OrderConfirmedEvent(orderId, seatId, eventId, holdId, null));

        verifyNoInteractions(seatStatusService);
    }

    @Test
    void properlySignedEventConfirmsTheSale() {
        String signature = new EventSigner(SECRET).sign(orderId, seatId, eventId, holdId);

        consumer.onOrderConfirmed(new OrderConfirmedEvent(orderId, seatId, eventId, holdId, signature));

        verify(seatStatusService).confirmSale(seatId, holdId);
    }
}
