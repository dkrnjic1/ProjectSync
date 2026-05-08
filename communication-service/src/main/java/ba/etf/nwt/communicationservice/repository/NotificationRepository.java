package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserId(Long userId);
    List<Notification> findByUserIdAndIsRead(Long userId, Boolean isRead);
    long countByUserIdAndIsRead(Long userId, Boolean isRead);

    // ── Entity graph queries — single JOIN for Notification + ProjectCache + UserCache ──
    @EntityGraph(value = "Notification.withCaches")
    @Query("SELECT n FROM Notification n WHERE n.userId = :userId ORDER BY n.id DESC")
    List<Notification> findAllForUserWithCaches(@Param("userId") Long userId);

    @EntityGraph(value = "Notification.withCaches")
    @Query("SELECT n FROM Notification n WHERE n.userId = :userId AND n.isRead = :isRead ORDER BY n.id DESC")
    List<Notification> findByUserIdAndIsReadWithCaches(@Param("userId") Long userId,
                                                       @Param("isRead") Boolean isRead);

    @EntityGraph(value = "Notification.withCaches")
    @Query("SELECT n FROM Notification n WHERE n.userId = :userId AND n.type = :type ORDER BY n.id DESC")
    List<Notification> findByUserIdAndTypeWithCaches(@Param("userId") Long userId,
                                                     @Param("type") NotificationType type);

    @EntityGraph(value = "Notification.withCaches")
    @Query("SELECT n FROM Notification n WHERE n.userId = :userId AND n.projectId = :projectId ORDER BY n.id DESC")
    List<Notification> findByUserIdAndProjectIdWithCaches(@Param("userId") Long userId,
                                                          @Param("projectId") Long projectId);

    // Combined optional filter — each param is nullable (no filter applied when null)
    @EntityGraph(value = "Notification.withCaches")
    @Query("""
            SELECT n FROM Notification n
            WHERE n.userId = :userId
              AND (:type      IS NULL OR n.type      = :type)
              AND (:isRead    IS NULL OR n.isRead    = :isRead)
              AND (:projectId IS NULL OR n.projectId = :projectId)
            ORDER BY n.id DESC
            """)
    List<Notification> findByUserIdFiltered(@Param("userId")    Long userId,
                                            @Param("type") NotificationType type,
                                            @Param("isRead")    Boolean isRead,
                                            @Param("projectId") Long projectId);

    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.userId = :userId AND n.isRead = false")
    int bulkMarkAsReadForUser(@Param("userId") Long userId);

    @Query("SELECT n.userId, COUNT(n) FROM Notification n WHERE n.isRead = false GROUP BY n.userId")
    List<Object[]> countUnreadGroupedByUser();
}