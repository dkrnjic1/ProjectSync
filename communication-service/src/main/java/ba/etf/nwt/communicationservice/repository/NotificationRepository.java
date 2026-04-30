package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByUserId(Long userId);
    List<Notification> findByUserIdAndIsRead(Long userId, Boolean isRead);
    long countByUserIdAndIsRead(Long userId, Boolean isRead);

    // ── Custom JPQL — bulk mark-as-read in a single UPDATE (not auto-derivable) ─
    // A derived method cannot express a bulk UPDATE — it would require fetching
    // all entities first and saving them individually.
    @Modifying
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.userId = :userId AND n.isRead = false")
    int bulkMarkAsReadForUser(@Param("userId") Long userId);

    // Custom JPQL — count unread grouped by userId (not expressible as a derived method)
    @Query("SELECT n.userId, COUNT(n) FROM Notification n WHERE n.isRead = false GROUP BY n.userId")
    List<Object[]> countUnreadGroupedByUser();

    // Custom JPQL — keyword search in message body for a specific user
    @Query("""
            SELECT n FROM Notification n
            WHERE n.userId = :userId
              AND LOWER(n.message) LIKE LOWER(CONCAT('%', :keyword, '%'))
            """)
    List<Notification> searchByKeywordForUser(@Param("userId") Long userId,
                                              @Param("keyword") String keyword);

    // Custom JPQL — fetch all unread across all users, ordered by userId then id
    // (used in admin/reporting endpoints — not derivable with combined order)
    @Query("SELECT n FROM Notification n WHERE n.isRead = false ORDER BY n.userId ASC, n.notificationId ASC")
    List<Notification> findAllUnreadOrdered();
}