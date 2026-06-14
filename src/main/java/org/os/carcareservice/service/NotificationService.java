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


    /**
     * Retrieve notifications for a user with optional status and type filters,
     * ordered by creation time descending (newest first).
     *
     * @param userId the user id
     * @param status optional status filter (e.g. "Unread", "Read"); null or blank means no filter
     * @param type   optional type filter (e.g. "SYSTEM_ALERT"); null or blank means no filter
     * @return list of matching notifications
     */
    public List<NotificationDTO> getFilteredNotificationsByUserId(Long userId, String status, String type) {
        userRepository.findById(userId)
            .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));

        String statusParam = (status != null && !status.isBlank()) ? status : null;
        String typeParam = (type != null && !type.isBlank()) ? type : null;

        List<Notification> notifications = notificationRepository.findByUserIdWithFilters(
                userId, statusParam, typeParam);

        if (notifications.isEmpty()) {
            throw new NotFoundException("No notifications found for user with id: " + userId);
        }

        return notifications.stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public List<NotificationDTO> getNotificationsByUserId(Long userId) {
        return getFilteredNotificationsByUserId(userId, null, null);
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

    /**
     * Mark every unread notification for the given user as read in a single bulk update.
     *
     * @return the number of notifications that were updated
     */
    @Transactional
    public int markAllAsReadForUser(Long userId) {
        userRepository.findById(userId)
            .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));

        return notificationRepository.markAllAsReadByUserId(userId);
    }

    @Transactional
    public void deleteNotification(Integer notificationId) {
        if (!notificationRepository.existsById(notificationId)) {
            throw new NotFoundException("Notification not found with id: " + notificationId);
        }
        notificationRepository.deleteById(notificationId);
    }

    // ---------------------------------------------------------------------------
    // Unified notification creation — every send path delegates to these methods
    // so that status values, timestamps and persistence are always consistent.
    // ---------------------------------------------------------------------------

    /**
     * Create and persist notifications for a list of users using a single,
     * consistent status ("Unread"), timestamp and batch-save strategy.
     */
    @Transactional
    private List<NotificationDTO> createAndSaveNotifications(String message, String type, List<User> users) {
        if (users.isEmpty()) {
            throw new NotFoundException("No users found to send notification.");
        }

        LocalDateTime now = LocalDateTime.now();
        List<Notification> notifications = users.stream()
                .map(user -> new Notification(user, message, type, STATUS_UNREAD, now))
                .toList();

        List<Notification> saved = notificationRepository.saveAll(notifications);

        return saved.stream()
                .map(this::convertToDTO)
                .toList();
    }

    /**
     * Convenience overload that creates a notification for exactly one user.
     */
    @Transactional
    private NotificationDTO createAndSaveNotification(String message, String type, User user) {
        return createAndSaveNotifications(message, type, List.of(user)).get(0);
    }

    // ---------------------------------------------------------------------------
    // Public send methods — all delegate to the unified creation helpers above
    // ---------------------------------------------------------------------------

    @Transactional
    public List<NotificationDTO> broadcastNotification(String message, String type) {
        List<User> users = userRepository.findAll();
        return createAndSaveNotifications(message, type, users);
    }

    @Transactional
    public NotificationDTO notifyCustomer(Long customerId, String message, String type) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new NotFoundException("Customer not found with id: " + customerId));

        if (!(customer instanceof Customer)) {
            throw new NotFoundException("User with id " + customerId + " is not a customer.");
        }

        return createAndSaveNotification(message, type, customer);
    }

    @Transactional
    public NotificationDTO notifyProvider(Long providerId, String message, String type) {
        User provider = userRepository.findById(providerId)
                .orElseThrow(() -> new NotFoundException("Provider not found with id: " + providerId));

        if (!(provider instanceof Provider)) {
            throw new NotFoundException("User with id " + providerId + " is not a provider.");
        }

        return createAndSaveNotification(message, type, provider);
    }

    @Transactional
    public void notifyAllCustomers(String message, String type) {
        List<User> customers = userRepository.findByRole(Role.CUSTOMER);
        createAndSaveNotifications(message, type, customers);
    }

    @Transactional
    public void notifyAllProviders(String message, String type) {
        List<User> providers = userRepository.findByRole(Role.PROVIDER);
        createAndSaveNotifications(message, type, providers);
    }

    @Transactional
    public void notifyAllAdmins(String message, String type) {
        List<User> admins = userRepository.findByRole(Role.ADMIN);
        createAndSaveNotifications(message, type, admins);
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

}
