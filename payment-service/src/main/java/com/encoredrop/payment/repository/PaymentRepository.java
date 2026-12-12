package com.encoredrop.payment.repository;

import com.encoredrop.payment.entity.PaymentRecord;
import com.encoredrop.payment.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<PaymentRecord, UUID> {
    Optional<PaymentRecord> findByRazorpayOrderId(String razorpayOrderId);

    Optional<PaymentRecord> findFirstByOrderIdAndStatus(UUID orderId, PaymentStatus status);

    boolean existsByOrderIdAndStatusIn(UUID orderId, Collection<PaymentStatus> statuses);

    boolean existsByRazorpayPaymentId(String razorpayPaymentId);

    List<PaymentRecord> findByStatusAndCreatedAtBetween(PaymentStatus status, Instant from, Instant to);

    List<PaymentRecord> findByStatusAndUpdatedAtBefore(PaymentStatus status, Instant cutoff);

    List<PaymentRecord> findByStatus(PaymentStatus status);
}
