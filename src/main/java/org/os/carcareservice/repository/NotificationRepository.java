package org.os.carcareservice.repository;

import org.os.carcareservice.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Integer> {
    List<Notification> findByUserId(Long userId);

    Optional<Notification> findByNotificationIdAndUserId(Integer notificationId, Long userId);

    /**
     * Query notifications for a user with optional status and type filters,
     * always ordered by creation time descending (newest first).
     * Pass null for status or type to skip that filter.
     */
    @Query("SELECT n FROM Notification n WHERE n.user.id = :userId " +
            "AND (:status IS NULL OR n.status = :status) " +
            "AND (:type IS NULL OR n.type = :type) " +
            "ORDER BY n.createdAt DESC")
    List<Notification> findByUserIdWithFilters(@Param("userId") Long userId,
                                               @Param("status") String status,
                                               @Param("type") String type);

    /**
     * Bulk-update all unread notifications for a given user to "Read".
     */
    @Modifying
    @Query("UPDATE Notification n SET n.status = 'Read' WHERE n.user.id = :userId AND n.status = 'Unread'")
    int markAllAsReadByUserId(@Param("userId") Long userId);
}
