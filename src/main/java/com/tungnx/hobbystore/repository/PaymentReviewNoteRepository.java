package com.tungnx.hobbystore.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.tungnx.hobbystore.entity.PaymentReviewNote;

public interface PaymentReviewNoteRepository extends JpaRepository<PaymentReviewNote, Long> {
    Page<PaymentReviewNote> findByOrderIdOrderByIdDesc(Long orderId, Pageable pageable);
}
