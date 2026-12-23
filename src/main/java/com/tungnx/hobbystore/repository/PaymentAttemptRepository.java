package com.tungnx.hobbystore.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tungnx.hobbystore.entity.PaymentAttempt;
import com.tungnx.hobbystore.enums.PaymentAttemptStatus;

import jakarta.persistence.LockModeType;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {

    Optional<PaymentAttempt> findByTransactionReference(String transactionReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentAttempt p WHERE p.transactionReference = :reference")
    Optional<PaymentAttempt> findByTransactionReferenceForUpdate(@Param("reference") String reference);

    Optional<PaymentAttempt> findFirstByOrderIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            Long orderId,
            PaymentAttemptStatus status,
            LocalDateTime now);

    List<PaymentAttempt> findByOrderIdAndStatus(Long orderId, PaymentAttemptStatus status);

    List<PaymentAttempt> findByOrderIdOrderByCreatedAtDesc(Long orderId);
}
