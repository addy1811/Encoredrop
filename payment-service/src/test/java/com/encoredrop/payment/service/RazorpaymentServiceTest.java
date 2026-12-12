package com.encoredrop.payment.service;

import com.encoredrop.payment.client.InventoryClient;
import com.encoredrop.payment.client.InventoryClient.HoldCheck;
import com.encoredrop.payment.client.OrderClient;
import com.encoredrop.payment.client.OrderClient.InternalOrder;
import com.encoredrop.payment.config.RazorpayProperties;
import com.encoredrop.payment.entity.PaymentRecord;
import com.encoredrop.payment.entity.PaymentStatus;
import com.encoredrop.payment.kafka.PaymentCompletedEvent;
import com.encoredrop.payment.outbox.OutboxService;
import com.encoredrop.payment.repository.PaymentRepository;
import com.encoredrop.payment.repository.WebhookEventRepository;
import com.encoredrop.payment.security.EventSigner;
import com.razorpay.Payment;
import com.razorpay.RazorpayClient;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** Phase 7 scenarios for the payment path. Razorpay's SDK is mocked; signature checks use the real SDK. */
@ExtendWith(MockitoExtension.class)
class RazorpayPaymentServiceTest {

    private static final String KEY_SECRET = "test_key_secret";
    private static final String WEBHOOK_SECRET = "test_webhook_secret";

    @Mock RazorpayClient razorpay;
    @Mock com.razorpay.OrderClient razorpayOrders;
    @Mock com.razorpay.PaymentClient razorpayPayments;
    @Mock OrderClient orders;
    @Mock InventoryClient inventory;
    @Mock PaymentRepository payments;
    @Mock WebhookEventRepository webhookEvents;
    @Mock OutboxService outbox;

    private final EventSigner signer = new EventSigner("x".repeat(40));
    private final UUID orderId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID seatId = UUID.randomUUID();
    private final UUID eventId = UUID.randomUUID();
    private final UUID holdId = UUID.randomUUID();

    private RazorpayPaymentService service;
    private PaymentRecord attempt;

    @BeforeEach
    void setUp() {
        razorpay.orders = razorpayOrders;
        razorpay.payments = razorpayPayments;
        service = serviceWithWebhookSecret(WEBHOOK_SECRET);
        attempt = new PaymentRecord(orderId, userId, "order_rzp1", 50000, "INR");
    }

    private RazorpayPaymentService serviceWithWebhookSecret(String webhookSecret) {
        return new RazorpayPaymentService(razorpay, new RazorpayProperties("rzp_test_key", KEY_SECRET, webhookSecret),
                orders, inventory, payments, webhookEvents, outbox, signer);
    }

    // ---- who may verify ----

    @Test
    void customerCannotVerifyAnotherCustomersPayment() throws Exception {
        when(payments.findByRazorpayOrderId("order_rzp1")).thenReturn(Optional.of(attempt));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.verify(orderId, UUID.randomUUID(), "order_rzp1", "pay_1", goodSignature()));

        assertEquals(404, ex.getStatusCode().value());
        verifyNoInteractions(razorpayPayments, outbox);
    }

    @Test
    void invalidRazorpaySignatureIsRejectedBeforeAnythingElse() {
        when(payments.findByRazorpayOrderId("order_rzp1")).thenReturn(Optional.of(attempt));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.verify(orderId, userId, "order_rzp1", "pay_1", "forged"));

        assertEquals(400, ex.getStatusCode().value());
        verifyNoInteractions(razorpayPayments, outbox);
    }

    // ---- what Razorpay says about the payment ----

    @Test
    void authorizedButNotCapturedIsNeverConfirmed() throws Exception {
        givenAttempt();
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("authorized", 50000, "INR", "order_rzp1"));

        assertEquals("PENDING", service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        verifyNoInteractions(outbox);
    }

    @Test
    void paymentWithTheWrongAmountIsRejected() throws Exception {
        givenAttempt();
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 100, "INR", "order_rzp1"));

        assertThrows(ResponseStatusException.class,
                () -> service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        verifyNoInteractions(outbox);
    }

    @Test
    void paymentInAnotherCurrencyIsRejected() throws Exception {
        givenAttempt();
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 50000, "USD", "order_rzp1"));

        assertThrows(ResponseStatusException.class,
                () -> service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        verifyNoInteractions(outbox);
    }

    @Test
    void paymentBelongingToADifferentRazorpayOrderIsRejected() throws Exception {
        givenAttempt();
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 50000, "INR", "order_OTHER"));

        assertThrows(ResponseStatusException.class,
                () -> service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        verifyNoInteractions(outbox);
    }

    // ---- success, duplicates, late payment ----

    @Test
    void capturedPaymentForAPayableOrderPublishesASignedEventOnce() throws Exception {
        givenAttempt();
        givenPayableOrder();
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 50000, "INR", "order_rzp1"));

        assertEquals("CAPTURED", service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));
        // The same payment reported again (double click, retry) must not fulfil the order twice.
        assertEquals("CAPTURED", service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(outbox, times(1)).add(eq("encoredrop.payment.completed"), eq(orderId.toString()),
                eq("paymentCompleted"), event.capture());
        PaymentCompletedEvent sent = (PaymentCompletedEvent) event.getValue();
        assertEquals(50000, sent.amountPaise());
        assertTrue(signer.verify(sent.signature(), sent.eventId(), sent.orderId(), sent.paymentId(), sent.amountPaise()));
        assertEquals(PaymentStatus.CAPTURED, attempt.getStatus());
    }

    @Test
    void paymentArrivingAfterTheReservationExpiredIsRefundedNotConfirmed() throws Exception {
        givenAttempt();
        when(orders.get(orderId)).thenReturn(order("AWAITING_PAYMENT"));
        when(inventory.check(seatId, holdId, eventId)).thenReturn(new HoldCheck(seatId, eventId, 50000, holdId, userId, false));
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 50000, "INR", "order_rzp1"));

        assertEquals("REFUNDED", service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        verify(razorpayPayments).refund(eq("pay_1"), any(JSONObject.class));
        verifyNoInteractions(outbox);
        assertEquals(PaymentStatus.REFUNDED, attempt.getStatus());
    }

    @Test
    void paymentForAnOrderThatAlreadyExpiredIsRefunded() throws Exception {
        givenAttempt();
        when(orders.get(orderId)).thenReturn(order("COMPENSATED"));
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 50000, "INR", "order_rzp1"));

        assertEquals("REFUNDED", service.verify(orderId, userId, "order_rzp1", "pay_1", goodSignature()));

        verify(razorpayPayments).refund(eq("pay_1"), any(JSONObject.class));
        verifyNoInteractions(outbox);
    }

    // ---- webhook ----

    @Test
    void webhookIsDisabledSafelyWithoutASecret() {
        RazorpayPaymentService noSecret = serviceWithWebhookSecret("");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> noSecret.handleWebhook("{}", "sig", "evt1"));

        assertEquals(503, ex.getStatusCode().value());
        verifyNoInteractions(razorpayPayments, outbox);
    }

    @Test
    void webhookWithABadSignatureIsRejected() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.handleWebhook("{\"event\":\"payment.captured\"}", "forged", "evt1"));

        assertEquals(400, ex.getStatusCode().value());
        verifyNoInteractions(razorpayPayments, outbox);
    }

    @Test
    void duplicateWebhookDeliveryDoesNothing() throws Exception {
        String payload = "{\"event\":\"payment.captured\"}";
        when(webhookEvents.existsById("evt1")).thenReturn(true);

        service.handleWebhook(payload, hmacHex(payload, WEBHOOK_SECRET), "evt1");

        verify(webhookEvents, never()).save(any());
        verifyNoInteractions(razorpayPayments, outbox);
    }

    @Test
    void capturedWebhookRefetchesThePaymentAndPublishesOnce() throws Exception {
        String payload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":"
                + "{\"id\":\"pay_1\",\"order_id\":\"order_rzp1\"}}}}";
        when(webhookEvents.existsById("evt1")).thenReturn(false);
        when(payments.findByRazorpayOrderId("order_rzp1")).thenReturn(Optional.of(attempt));
        givenPayableOrder();
        when(razorpayPayments.fetch("pay_1")).thenReturn(razorpayPayment("captured", 50000, "INR", "order_rzp1"));

        service.handleWebhook(payload, hmacHex(payload, WEBHOOK_SECRET), "evt1");

        verify(razorpayPayments).fetch("pay_1");   // the webhook body is never trusted on its own
        verify(outbox, times(1)).add(any(), any(), eq("paymentCompleted"), any());
    }

    @Test
    void failedPaymentWebhookNeverFailsTheOrder() throws Exception {
        String payload = "{\"event\":\"payment.failed\"}";
        when(webhookEvents.existsById("evt2")).thenReturn(false);

        service.handleWebhook(payload, hmacHex(payload, WEBHOOK_SECRET), "evt2");

        verifyNoInteractions(razorpayPayments, outbox);
    }

    // ---- helpers ----

    private void givenAttempt() {
        when(payments.findByRazorpayOrderId("order_rzp1")).thenReturn(Optional.of(attempt));
    }

    private void givenPayableOrder() {
        when(orders.get(orderId)).thenReturn(order("AWAITING_PAYMENT"));
        when(inventory.check(seatId, holdId, eventId)).thenReturn(new HoldCheck(seatId, eventId, 50000, holdId, userId, true));
    }

    private InternalOrder order(String status) {
        return new InternalOrder(orderId, userId, eventId, seatId, holdId, 50000, status);
    }

    private Payment razorpayPayment(String status, int amount, String currency, String razorpayOrderId) {
        return new Payment(new JSONObject().put("id", "pay_1").put("status", status).put("amount", amount)
                .put("currency", currency).put("order_id", razorpayOrderId));
    }

    private String goodSignature() throws Exception {
        return hmacHex("order_rzp1|pay_1", KEY_SECRET);
    }

    private static String hmacHex(String data, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }
}
