package com.bidlive.service;

import java.util.List;

import com.bidlive.dto.NotificationResponse;
import com.bidlive.entity.User;

public interface NotificationService {
    void notifyUser(User user, String message);
    List<NotificationResponse> getUserNotifications(User user);
    NotificationResponse markAsRead(User user, Long notificationId);
}
