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
    Optional<Notification> findByNotificationIdAndUserId(Integer notificationId, Long userId);

    @Query("SELECT n FROM Notification n WHERE n.user.id = :userId " +
            "AND (:status IS NULL OR n.status = :status) " +
            "AND (:type IS NULL OR n.type = :type) " +
            "ORDER BY n.createdAt DESC")
    List<Notification> findByUserWithFilters(@Param("userId") Long userId,
                                             @Param("status") String status,
                                             @Param("type") String type);

    @Modifying
    @Query("UPDATE Notification n SET n.status = :newStatus " +
            "WHERE n.user.id = :userId AND n.status = :oldStatus")
    int markAllAsReadByUserId(@Param("userId") Long userId,
                              @Param("oldStatus") String oldStatus,
                              @Param("newStatus") String newStatus);
}
