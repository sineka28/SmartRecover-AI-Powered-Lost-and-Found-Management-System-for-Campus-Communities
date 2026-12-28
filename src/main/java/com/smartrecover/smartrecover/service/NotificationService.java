package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.Notification;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.NotificationRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class NotificationService {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private UserRepository userRepository;

    public List<Notification> getUserNotifications(String userEmail) {
        User user = resolveUser(userEmail);
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    public long getUnreadCount(String userEmail) {
        User user = resolveUser(userEmail);
        return notificationRepository.countByUserIdAndIsRead(user.getId(), false);
    }

    @Transactional
    public Notification markAsRead(Long id, String userEmail) {
        User user = resolveUser(userEmail);
        Notification notif = notificationRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Notification not found: " + id));
        if (!notif.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied: this notification does not belong to you");
        }
        notif.setIsRead(true);
        return notificationRepository.save(notif);
    }

    @Transactional
    public void markAllAsRead(String userEmail) {
        User user = resolveUser(userEmail);
        List<Notification> notifs =
                notificationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        notifs.forEach(n -> n.setIsRead(true));
        notificationRepository.saveAll(notifs);
    }

    private User resolveUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }
}
