package com.bidlive.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.bidlive.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);
    long countByUserIdAndReadFalse(Long userId);
}
