package org.os.carcareservice.service;

import jakarta.transaction.Transactional;
import org.os.carcareservice.dto.NotificationDTO;
import org.os.carcareservice.entity.*;
import org.os.carcareservice.exception.NotFoundException;
import org.os.carcareservice.repository.NotificationRepository;
import org.os.carcareservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

import java.util.stream.Collectors;

@Service
public class NotificationService {

    private static final String STATUS_UNREAD = "Unread";
    private static final String STATUS_READ = "Read";

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    @Autowired
    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    public NotificationDTO getNotificationById(int notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
            .orElseThrow(() -> new NotFoundException("Notification not found with id: " + notificationId));
        return convertToDTO(notification);
    }


    public List<NotificationDTO> getNotificationsByUserId(Long userId, String status, String type) {
        userRepository.findById(userId)
            .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));

        String statusFilter = (status != null && !status.isBlank()) ? status : null;
        String typeFilter = (type != null && !type.isBlank()) ? type : null;

        return notificationRepository.findByUserWithFilters(userId, statusFilter, typeFilter)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public NotificationDTO markNotificationAsRead(Long userId, Integer notificationId) {

        userRepository.findById(userId)
            .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));

        Notification notification = notificationRepository.findByNotificationIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotFoundException("Notification not found with id: " + notificationId + " for user id: " + userId));

        notification.setStatus(STATUS_READ);
        Notification updatedNotification = notificationRepository.save(notification);

        return convertToDTO(updatedNotification);
    }

    @Transactional
    public int markAllNotificationsAsRead(Long userId) {
        userRepository.findById(userId)
            .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));

        return notificationRepository.markAllAsReadByUserId(userId, STATUS_UNREAD, STATUS_READ);
    }

    @Transactional
    public void deleteNotification(Integer notificationId) {
        if (!notificationRepository.existsById(notificationId)) {
            throw new NotFoundException("Notification not found with id: " + notificationId);
        }
        notificationRepository.deleteById(notificationId);
    }

    @Transactional
    public List<NotificationDTO> broadcastNotification(String message, String type) {
        List<User> users = userRepository.findAll();

        if (users.isEmpty()) {
            throw new NotFoundException("No users found to send broadcast notification.");
        }

        return createNotificationsForUsers(users, message, type);
    }

    private NotificationDTO convertToDTO(Notification notification) {
        NotificationDTO dto = new NotificationDTO();
        dto.setNotificationId(notification.getNotificationId());
        dto.setMessage(notification.getMessage());
        dto.setType(notification.getType());
        dto.setStatus(notification.getStatus());
        dto.setCreatedAt(notification.getCreatedAt());
        if (notification.getUser() != null) {
            dto.setUserId(notification.getUser().getId());
        }
        return dto;
    }

    @Transactional
    public NotificationDTO notifyCustomer(Long customerId, String message, String type) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new NotFoundException("Customer not found with id: " + customerId));

        if (!(customer instanceof Customer)) {
            throw new NotFoundException("User with id " + customerId + " is not a customer.");
        }

        Notification saved = notificationRepository.save(buildNotification(customer, message, type));
        return convertToDTO(saved);
    }

    @Transactional
    public NotificationDTO notifyProvider(Long providerId, String message, String type) {
        User provider = userRepository.findById(providerId)
                .orElseThrow(() -> new NotFoundException("Provider not found with id: " + providerId));

        if (!(provider instanceof Provider)) {
            throw new NotFoundException("User with id " + providerId + " is not a provider.");
        }

        Notification saved = notificationRepository.save(buildNotification(provider, message, type));
        return convertToDTO(saved);
    }

    @Transactional
    public void notifyAllCustomers(NotificationDTO dto) {
        createNotificationsForUsers(userRepository.findByRole(Role.CUSTOMER), dto.getMessage(), dto.getType());
    }

    @Transactional
    public void notifyAllProviders(NotificationDTO dto) {
        createNotificationsForUsers(userRepository.findByRole(Role.PROVIDER), dto.getMessage(), dto.getType());
    }

    @Transactional
    public void notifyAllAdmins(NotificationDTO dto) {
        createNotificationsForUsers(userRepository.findByRole(Role.ADMIN), dto.getMessage(), dto.getType());
    }

    private Notification buildNotification(User user, String message, String type) {
        return new Notification(user, message, type, STATUS_UNREAD, LocalDateTime.now());
    }

    private List<NotificationDTO> createNotificationsForUsers(List<User> users, String message, String type) {
        List<Notification> notifications = users.stream()
                .map(user -> buildNotification(user, message, type))
                .toList();

        return notificationRepository.saveAll(notifications).stream()
                .map(this::convertToDTO)
                .toList();
    }

}
