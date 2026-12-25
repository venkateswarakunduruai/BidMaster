package com.bidlive.websocket;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.bidlive.dto.BidUpdateEvent;
import com.bidlive.dto.NotificationResponse;

@Component
public class AuctionEventPublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public AuctionEventPublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void publishAuctionUpdateAfterCommit(BidUpdateEvent event) {
        runAfterCommit(() -> {
            messagingTemplate.convertAndSend("/topic/auctions/" + event.auctionId(), event);
            messagingTemplate.convertAndSend("/topic/auctions", event);
        });
    }

    public void sendUserNotificationAfterCommit(String userEmail, NotificationResponse notification) {
        runAfterCommit(() ->
                messagingTemplate.convertAndSendToUser(userEmail, "/queue/notifications", notification));
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
