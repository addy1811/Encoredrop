package com.encoredrop.order.repository;

import com.encoredrop.order.entity.Order;
import com.encoredrop.order.entity.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {
    Optional<Order> findByIdempotencyKey(String idempotencyKey);

    List<Order> findByStatusAndCreatedAtBefore(OrderStatus status, Instant cutoff);
}
