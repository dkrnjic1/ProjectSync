package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
}