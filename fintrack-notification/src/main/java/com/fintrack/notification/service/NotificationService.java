package com.fintrack.notification.service;

import com.fintrack.common.exception.BusinessException;
import com.fintrack.notification.dto.NotificationResponse;
import com.fintrack.notification.entity.Notification;
import com.fintrack.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    @Transactional
    public void createNotification(String userId, String title, String message, String type, String relatedEntityId, String relatedEntityType) {
        Notification notification = Notification.builder()
                .userId(userId)
                .title(title)
                .message(message)
                .type(type)
                .relatedEntityId(relatedEntityId)
                .relatedEntityType(relatedEntityType)
                .build();
        notificationRepository.save(notification);
        log.info("Notification created for user {}: {}", userId, title);
    }

    public Page<NotificationResponse> getNotificationsForUser(String userId, String status, Pageable pageable) {
        Page<Notification> notifications;
        if (status != null && !status.isEmpty()) {
            notifications = notificationRepository.findByUserIdAndStatus(userId, status, pageable);
        } else {
            notifications = notificationRepository.findByUserId(userId, pageable);
        }
        return notifications.map(this::mapToResponse);
    }

    @Transactional
    public NotificationResponse markAsRead(String id, String userId) {
        Notification notification = notificationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BusinessException("NOTIFICATION_NOT_FOUND", "Notification not found or unauthorized"));
        
        notification.setStatus("READ");
        notification = notificationRepository.save(notification);
        return mapToResponse(notification);
    }

    private NotificationResponse mapToResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .type(notification.getType())
                .status(notification.getStatus())
                .relatedEntityId(notification.getRelatedEntityId())
                .relatedEntityType(notification.getRelatedEntityType())
                .createdAt(notification.getCreatedAt())
                .build();
    }
}
