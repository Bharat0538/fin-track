package com.fintrack.subscription.repository;

import com.fintrack.subscription.entity.Subscription;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, String> {
    List<Subscription> findByUserId(String userId);
    Page<Subscription> findByUserId(String userId, Pageable pageable);
    List<Subscription> findByUserIdAndStatus(String userId, String status);
    Page<Subscription> findByUserIdAndStatus(String userId, String status, Pageable pageable);
    List<Subscription> findByNextBillingDateBeforeAndStatus(LocalDate date, String status);
}
