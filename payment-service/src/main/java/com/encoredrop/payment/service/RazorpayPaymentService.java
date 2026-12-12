package com.encoredrop.payment.service;

import com.encoredrop.payment.client.InventoryClient;
import com.encoredrop.payment.client.OrderClient;
import com.encoredrop.payment.client.OrderClient.InternalOrder;
import com.encoredrop.payment.config.RazorpayProperties;
import com.encoredrop.payment.entity.PaymentRecord;
import com.encoredrop.payment.entity.PaymentStatus;
import com.encoredrop.payment.entity.WebhookEvent;
import com.encoredrop.payment.kafka.KafkaTopics;
import com.encoredrop.payment.kafka.PaymentCompletedEvent;
import com.encoredrop.payment.outbox.OutboxService;
import com.encoredrop.payment.repository.PaymentRepository;
import com.encoredrop.payment.repository.WebhookEventRepository;
import com.encoredrop.payment.security.EventSigner;
import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Nothing from the browser is trusted. Every confirmation re-reads the real payment from Razorpay,
 * checks it against what WE stored when the attempt was created, and re-checks that the order and
 * the seat reservation are still payable. If money was taken for something no longer payable,
 * it is refunded.
 */
@Service
public class RazorpayPaymentService {

    private static final Logger log = LoggerFactory.getLogger(RazorpayPaymentService.class);
    private static final String CURRENCY = "INR";
    private static final List<PaymentStatus> PAID = List.of(PaymentStatus.CAPTURED, PaymentStatus.SETTLED);

    private final RazorpayClient razorpay;
    private final RazorpayProperties props;
    private final OrderClient orders;
    private final InventoryClient inventory;
    private final PaymentRepository payments;
    private final WebhookEventRepository webhookEvents;
    private final OutboxService outbox;
    private final EventSigner signer;

    public RazorpayPaymentService(RazorpayClient razorpay, RazorpayProperties props, OrderClient orders,
                                  InventoryClient inventory, PaymentRepository payments,
                                  WebhookEventRepository webhookEvents, OutboxService outbox,
                                  @Qualifier("paymentEventSigner") EventSigner signer) {
        this.razorpay = razorpay;
        this.props = props;
        this.orders = orders;
        this.inventory = inventory;
        this.payments = payments;
        this.webhookEvents = webhookEvents;
        this.outbox = outbox;
        this.signer = signer;
    }

    public record RazorpayOrderResponse(UUID orderId, String razorpayOrderId, long amount, String currency, String keyId) {
    }

    // ---------------------------------------------------------------- 1. start a payment attempt

    @Transactional
    public RazorpayOrderResponse createRazorpayOrder(UUID orderId, UUID userId) {
        InternalOrder order = orders.get(orderId);
        if (!order.userId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found.");   // do not reveal it exists
        }
        if (!"AWAITING_PAYMENT".equals(order.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order can no longer be paid.");
        }
        // The reservation must still be alive and the price must still be the seat's real price.
        var hold = inventory.check(order.seatId(), order.holdId(), order.eventId());
        if (!hold.valid() || hold.priceCents() != order.amountCents()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Your seat reservation has expired. Please pick the seat again.");
        }
        if (payments.existsByOrderIdAndStatusIn(orderId, PAID)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This order is already paid.");
        }

        // One open attempt per order: hand back the same Razorpay order instead of creating another.
        Optional<PaymentRecord> open = payments.findFirstByOrderIdAndStatus(orderId, PaymentStatus.CREATED);
        if (open.isPresent()) {
            return respond(open.get());
        }

        try {
            JSONObject request = new JSONObject();
            request.put("amount", order.amountCents());          // paise
            request.put("currency", CURRENCY);
            request.put("receipt", orderId.toString());
            request.put("notes", new JSONObject().put("orderId", orderId.toString()));
            Order created = razorpay.orders.create(request);
            String razorpayOrderId = created.get("id");
            PaymentRecord record = payments.save(
                    new PaymentRecord(orderId, userId, razorpayOrderId, order.amountCents(), CURRENCY));
            log.info("Razorpay order {} created for order {}", razorpayOrderId, orderId);
            return respond(record);
        } catch (RazorpayException e) {
            log.error("Razorpay order creation failed for {}", orderId, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not start the payment. Try again.");
        }
    }

    private RazorpayOrderResponse respond(PaymentRecord p) {
        return new RazorpayOrderResponse(p.getOrderId(), p.getRazorpayOrderId(), p.getAmountPaise(), p.getCurrency(), props.keyId());
    }

    // ---------------------------------------------------------------- 2. browser reports a result

    /** @return CAPTURED, PENDING (not captured yet), REFUNDED, or the existing status on a repeat call */
    @Transactional
    public String verify(UUID orderId, UUID userId, String razorpayOrderId, String paymentId, String signature) {
        // Must be an attempt WE created, for this order, by this user.
        PaymentRecord payment = payments.findByRazorpayOrderId(razorpayOrderId)
                .filter(p -> p.getOrderId().equals(orderId) && p.getUserId().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment attempt not found."));

        if (!validPaymentSignature(razorpayOrderId, paymentId, signature)) {
            // Never fail the order here: a forged request must not be able to release anyone's seat.
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid payment signature.");
        }
        return settle(payment, paymentId);
    }

    /** Shared by verify, webhook and reconciliation. */
    String settle(PaymentRecord payment, String paymentId) {
        com.razorpay.Payment actual = fetchPayment(paymentId);   // the real payment, straight from Razorpay
        String actualOrderId = actual.get("order_id");
        String currency = actual.get("currency");
        String status = actual.get("status");
        Number amount = actual.get("amount");

        if (!payment.getRazorpayOrderId().equals(actualOrderId) || !CURRENCY.equals(currency)
                || amount.longValue() != payment.getAmountPaise()) {
            log.error("Payment {} does not match attempt {} (order={}, currency={}, amount={})",
                    paymentId, payment.getId(), actualOrderId, currency, amount);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment details do not match this order.");
        }
        if (!"captured".equals(status)) {
            return "PENDING";   // authorized/created/failed is not money received; the webhook or reconciler will follow up
        }
        if (paymentId.equals(payment.getRazorpayPaymentId())) {
            return payment.getStatus().name();   // already handled: repeat calls are harmless
        }
        if (payment.getStatus() != PaymentStatus.CREATED || payments.existsByRazorpayPaymentId(paymentId)) {
            // A second payment for an order that is already settled/refunded: give the money back.
            log.error("Duplicate charge: payment {} for attempt {} already {}", paymentId, payment.getId(), payment.getStatus());
            refund(paymentId, amount.longValue());
            return "REFUNDED_DUPLICATE";
        }

        InternalOrder order = orders.get(payment.getOrderId());
        boolean payable = "AWAITING_PAYMENT".equals(order.status())
                && inventory.check(order.seatId(), order.holdId(), order.eventId()).valid();
        if (!payable) {
            // Late success: the reservation or order expired before the money arrived.
            log.warn("Payment {} captured but order {} is {} / reservation gone; refunding",
                    paymentId, order.id(), order.status());
            if (refund(paymentId, payment.getAmountPaise())) {
                payment.markRefunded(paymentId);
            } else {
                payment.markRefundFailed(paymentId);   // retried by the reconciler
            }
            payments.save(payment);
            return "REFUNDED";
        }

        payment.markCaptured(paymentId);
        payments.save(payment);
        UUID eventId = UUID.randomUUID();
        String signature = signer.sign(eventId, payment.getOrderId(), paymentId, payment.getAmountPaise());
        outbox.add(KafkaTopics.PAYMENT_COMPLETED, payment.getOrderId().toString(), "paymentCompleted",
                new PaymentCompletedEvent(eventId, payment.getOrderId(), paymentId, payment.getAmountPaise(), signature));
        return "CAPTURED";
    }

    // ---------------------------------------------------------------- 3. Razorpay -> us

    @Transactional
    public void handleWebhook(String payload, String signature, String eventId) {
        if (props.webhookSecret() == null || props.webhookSecret().isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Webhook processing is disabled.");
        }
        boolean valid;
        try {
            valid = signature != null && Utils.verifyWebhookSignature(payload, signature, props.webhookSecret());
        } catch (RazorpayException e) {
            valid = false;
        }
        if (!valid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid webhook signature.");
        }
        if (eventId == null || eventId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing webhook event id.");
        }
        if (webhookEvents.existsById(eventId)) {
            log.info("Webhook {} already processed", eventId);
            return;
        }

        JSONObject json = new JSONObject(payload);
        String type = json.optString("event");
        // Recorded in the same transaction as the work: if processing fails and returns 5xx, this row
        // rolls back too, so Razorpay's retry is processed properly.
        webhookEvents.save(new WebhookEvent(eventId, type));

        if (!"payment.captured".equals(type)) {
            return;   // payment.failed is not terminal (the buyer can retry), so it never fails an order
        }
        JSONObject entity = json.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
        String paymentId = entity.getString("id");
        String razorpayOrderId = entity.optString("order_id", null);
        Optional<PaymentRecord> payment = razorpayOrderId == null ? Optional.empty()
                : payments.findByRazorpayOrderId(razorpayOrderId);
        if (payment.isEmpty()) {
            log.warn("Webhook for Razorpay order {} we never created; ignoring", razorpayOrderId);
            return;
        }
        settle(payment.get(), paymentId);   // re-fetches the payment from Razorpay; the webhook body is never trusted
    }

    // ---------------------------------------------------------------- 4. reconciliation (scheduler)

    /** Buyer paid but the browser never reported back: ask Razorpay. */
    @Transactional
    public void reconcileCreated(UUID paymentRecordId) {
        PaymentRecord payment = payments.findById(paymentRecordId).orElse(null);
        if (payment == null || payment.getStatus() != PaymentStatus.CREATED) {
            return;
        }
        try {
            for (com.razorpay.Payment candidate : razorpay.orders.fetchPayments(payment.getRazorpayOrderId())) {
                String status = candidate.get("status");
                if ("captured".equals(status)) {
                    settle(payment, candidate.get("id"));
                    return;
                }
            }
        } catch (RazorpayException e) {
            log.warn("Could not reconcile {}: {}", payment.getRazorpayOrderId(), e.getMessage());
        }
    }

    /** We took the money; make sure the order really got confirmed, otherwise refund. */
    @Transactional
    public void reconcileCaptured(UUID paymentRecordId) {
        PaymentRecord payment = payments.findById(paymentRecordId).orElse(null);
        if (payment == null || payment.getStatus() != PaymentStatus.CAPTURED) {
            return;
        }
        String orderStatus = orders.get(payment.getOrderId()).status();
        if ("CONFIRMED".equals(orderStatus)) {
            payment.markSettled();
        } else if (!"AWAITING_PAYMENT".equals(orderStatus)) {
            log.warn("Order {} is {} but payment {} was captured; refunding",
                    payment.getOrderId(), orderStatus, payment.getRazorpayPaymentId());
            if (refund(payment.getRazorpayPaymentId(), payment.getAmountPaise())) {
                payment.markRefunded(payment.getRazorpayPaymentId());
            } else {
                payment.markRefundFailed(payment.getRazorpayPaymentId());
            }
        }
        payments.save(payment);
    }

    @Transactional
    public void retryRefund(UUID paymentRecordId) {
        PaymentRecord payment = payments.findById(paymentRecordId).orElse(null);
        if (payment == null || payment.getStatus() != PaymentStatus.REFUND_FAILED) {
            return;
        }
        if (refund(payment.getRazorpayPaymentId(), payment.getAmountPaise())) {
            payment.markRefunded(payment.getRazorpayPaymentId());
            payments.save(payment);
        }
    }

    // ---------------------------------------------------------------- helpers

    private boolean validPaymentSignature(String razorpayOrderId, String paymentId, String signature) {
        try {
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", razorpayOrderId);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);
            return Utils.verifyPaymentSignature(attributes, props.keySecret());
        } catch (RazorpayException e) {
            return false;
        }
    }

    private com.razorpay.Payment fetchPayment(String paymentId) {
        try {
            return razorpay.payments.fetch(paymentId);
        } catch (RazorpayException e) {
            log.error("Could not fetch payment {} from Razorpay", paymentId, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not confirm the payment with Razorpay.");
        }
    }

    private boolean refund(String paymentId, long amountPaise) {
        try {
            razorpay.payments.refund(paymentId, new JSONObject().put("amount", amountPaise));
            return true;
        } catch (RazorpayException e) {
            log.error("REFUND FAILED for payment {} ({} paise); will retry", paymentId, amountPaise, e);
            return false;
        }
    }
}
