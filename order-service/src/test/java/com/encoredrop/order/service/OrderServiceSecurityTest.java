package com.encoredrop.order.service;

import com.encoredrop.order.client.InventoryClient;
import com.encoredrop.order.client.InventoryClient.HoldCheck;
import com.encoredrop.order.dto.CreateOrderRequest;
import com.encoredrop.order.entity.Order;
import com.encoredrop.order.entity.OrderStatus;
import com.encoredrop.order.exception.OrderNotFoundException;
import com.encoredrop.order.kafka.OrderConfirmedEvent;
import com.encoredrop.order.kafka.PaymentCompletedEvent;
import com.encoredrop.order.outbox.OutboxService;
import com.encoredrop.order.repository.OrderRepository;
import com.encoredrop.order.repository.ProcessedEventRepository;
import com.encoredrop.order.security.EventSigner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderServiceSecurityTest {

    @Mock OrderRepository orders;
    @Mock OutboxService outbox;
    @Mock ProcessedEventRepository processed;
    @Mock InventoryClient inventory;

    private final EventSigner paymentSigner = new EventSigner("p".repeat(40));
    private final EventSigner orderSigner = new EventSigner("o".repeat(40));
    private final UUID customerA = UUID.randomUUID();
    private final UUID customerB = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final UUID seatId = UUID.randomUUID();
    private final UUID holdId = UUID.randomUUID();

    private OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(orders, outbox, processed, paymentSigner, orderSigner, inventory, 360);
    }

    // ---- creating an order ----

    @Test
    void priceAndOwnerComeFromTheServerNotTheClient() {
        when(orders.findByIdempotencyKey("k1")).thenReturn(Optional.empty());
        when(inventory.check(seatId, holdId, eventId)).thenReturn(new HoldCheck(seatId, eventId, 75000, holdId, customerA, true));
        when(orders.save(any(Order.class))).thenAnswer(i -> i.getArgument(0));

        service.createOrder(new CreateOrderRequest("k1", eventId, seatId, holdId), customerA);

        ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
        verify(orders).save(saved.capture());
        assertEquals(75000, saved.getValue().getAmountCents());
        assertEquals(customerA, saved.getValue().getUserId());
        assertEquals(OrderStatus.AWAITING_PAYMENT, saved.getValue().getStatus());
    }

    @Test
    void cannotOrderAnotherCustomersHeldSeat() {
        when(orders.findByIdempotencyKey("k1")).thenReturn(Optional.empty());
        when(inventory.check(seatId, holdId, eventId)).thenReturn(new HoldCheck(seatId, eventId, 75000, holdId, customerB, true));

        assertThrows(ResponseStatusException.class,
                () -> service.createOrder(new CreateOrderRequest("k1", eventId, seatId, holdId), customerA));

        verify(orders, never()).save(any());
    }

    @Test
    void cannotOrderWithAnExpiredHold() {
        when(orders.findByIdempotencyKey("k1")).thenReturn(Optional.empty());
        when(inventory.check(seatId, holdId, eventId)).thenReturn(new HoldCheck(seatId, eventId, 75000, holdId, customerA, false));

        assertThrows(ResponseStatusException.class,
                () -> service.createOrder(new CreateOrderRequest("k1", eventId, seatId, holdId), customerA));
    }

    @Test
    void anotherCustomersIdempotencyKeyIsRefused() {
        when(orders.findByIdempotencyKey("k1")).thenReturn(Optional.of(newOrder(customerB, 1000)));

        assertThrows(ResponseStatusException.class,
                () -> service.createOrder(new CreateOrderRequest("k1", eventId, seatId, holdId), customerA));

        verifyNoInteractions(inventory);
    }

    // ---- reading an order (IDOR) ----

    @Test
    void customerCannotReadAnotherCustomersOrder() {
        Order order = newOrder(customerB, 1000);
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));

        assertThrows(OrderNotFoundException.class, () -> service.getOrder(order.getId(), customerA, false));
    }

    @Test
    void ownerAndAdminCanReadTheOrder() {
        Order order = newOrder(customerB, 1000);
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));

        assertNotNull(service.getOrder(order.getId(), customerB, false));
        assertNotNull(service.getOrder(order.getId(), customerA, true));
    }

    // ---- Kafka payment events ----

    @Test
    void forgedPaymentCompletedEventIsIgnored() {
        UUID orderId = UUID.randomUUID();

        service.handlePaymentCompleted(new PaymentCompletedEvent(UUID.randomUUID(), orderId, "pay_1", 1000, "forged"));

        verifyNoInteractions(orders, outbox);
    }

    @Test
    void validPaymentConfirmsTheOrderAndEmitsASignedOrderConfirmed() {
        Order order = newOrder(customerA, 50000);
        order.markAwaitingPayment();
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));

        service.handlePaymentCompleted(signedEvent(order.getId(), 50000));

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(outbox).add(eq("encoredrop.order.confirmed"), eq(order.getId().toString()), eq("orderConfirmed"), event.capture());
        OrderConfirmedEvent sent = (OrderConfirmedEvent) event.getValue();
        assertTrue(orderSigner.verify(sent.signature(), sent.orderId(), sent.seatId(), sent.eventId(), sent.holdId()));
    }

    @Test
    void duplicateDeliveryOfTheSameEventIsIgnored() {
        PaymentCompletedEvent event = signedEvent(UUID.randomUUID(), 50000);
        when(processed.existsById(event.eventId())).thenReturn(true);

        service.handlePaymentCompleted(event);

        verifyNoInteractions(orders, outbox);
    }

    @Test
    void paymentWithTheWrongAmountDoesNotConfirm() {
        Order order = newOrder(customerA, 50000);
        order.markAwaitingPayment();
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));

        service.handlePaymentCompleted(signedEvent(order.getId(), 100));

        assertEquals(OrderStatus.AWAITING_PAYMENT, order.getStatus());
        verifyNoInteractions(outbox);
    }

    @Test
    void paymentForAnExpiredOrderDoesNotConfirmIt() {
        Order order = newOrder(customerA, 50000);
        order.markPaymentFailed();
        order.markCompensated();
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));

        service.handlePaymentCompleted(signedEvent(order.getId(), 50000));

        assertEquals(OrderStatus.COMPENSATED, order.getStatus());
        verifyNoInteractions(outbox);
    }

    // ---- expiry ----

    @Test
    void unpaidOrdersExpireAndRequestASeatRelease() {
        Order order = newOrder(customerA, 50000);
        order.markAwaitingPayment();
        when(orders.findByStatusAndCreatedAtBefore(eq(OrderStatus.AWAITING_PAYMENT), any(Instant.class)))
                .thenReturn(List.of(order));

        assertEquals(1, service.expireStaleOrders());

        assertEquals(OrderStatus.COMPENSATED, order.getStatus());
        verify(outbox).add(eq("encoredrop.seat.release-requested"), eq(order.getId().toString()), eq("seatReleaseRequested"), any());
    }

    // ---- helpers ----

    private Order newOrder(UUID owner, long amount) {
        Order order = new Order("key-" + UUID.randomUUID(), owner, eventId, seatId, holdId, amount);
        ReflectionTestUtils.setField(order, "id", UUID.randomUUID());
        return order;
    }

    private PaymentCompletedEvent signedEvent(UUID orderId, long amountPaise) {
        UUID eventUuid = UUID.randomUUID();
        return new PaymentCompletedEvent(eventUuid, orderId, "pay_1", amountPaise,
                paymentSigner.sign(eventUuid, orderId, "pay_1", amountPaise));
    }
}
