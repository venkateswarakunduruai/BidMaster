package com.bidlive.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.bidlive.dto.NotificationResponse;
import com.bidlive.entity.Notification;
import com.bidlive.entity.User;
import com.bidlive.exception.ForbiddenException;
import com.bidlive.exception.ResourceNotFoundException;
import com.bidlive.repository.NotificationRepository;
import com.bidlive.websocket.AuctionEventPublisher;

@Service
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final AuctionEventPublisher eventPublisher;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            AuctionEventPublisher eventPublisher) {
        this.notificationRepository = notificationRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public void notifyUser(User user, String message) {
        if (user == null) return;
        Notification n = new Notification();
        n.setUser(user);
        n.setMessage(message);
        n.setRead(false);
        Notification saved = notificationRepository.save(n);
        eventPublisher.sendUserNotificationAfterCommit(user.getEmail(), toDto(saved));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponse> getUserNotifications(User user) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(User user, Long notificationId) {
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found."));
        if (!n.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You cannot modify another user's notification.");
        }
        n.setRead(true);
        return toDto(notificationRepository.save(n));
    }

    private NotificationResponse toDto(Notification n) {
        return new NotificationResponse(n.getId(), n.getMessage(), n.isRead(), n.getCreatedAt());
    }
}
