package com.encoredrop.payment.scheduler;

import com.encoredrop.payment.entity.PaymentRecord;
import com.encoredrop.payment.entity.PaymentStatus;
import com.encoredrop.payment.repository.PaymentRepository;
import com.encoredrop.payment.service.RazorpayPaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Consumer;

/** Safety net for every "we are not sure" case: closed tabs, lost webhooks, failed refunds. */
@Component
public class PaymentReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciliationScheduler.class);

    private final PaymentRepository payments;
    private final RazorpayPaymentService service;

    public PaymentReconciliationScheduler(PaymentRepository payments, RazorpayPaymentService service) {
        this.payments = payments;
        this.service = service;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void run() {
        Instant now = Instant.now();
        each(payments.findByStatusAndCreatedAtBetween(PaymentStatus.CREATED,
                now.minus(Duration.ofDays(1)), now.minusSeconds(120)), p -> service.reconcileCreated(p.getId()));
        each(payments.findByStatusAndUpdatedAtBefore(PaymentStatus.CAPTURED, now.minusSeconds(120)),
                p -> service.reconcileCaptured(p.getId()));
        each(payments.findByStatus(PaymentStatus.REFUND_FAILED), p -> service.retryRefund(p.getId()));
    }

    private void each(List<PaymentRecord> list, Consumer<PaymentRecord> action) {
        for (PaymentRecord p : list) {
            try {
                action.accept(p);
            } catch (RuntimeException e) {
                log.warn("Reconciliation of payment {} failed: {}", p.getId(), e.toString());
            }
        }
    }
}
