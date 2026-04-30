package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @Mock
    private UserCacheService userCacheService;

    @InjectMocks
    private NotificationService service;

    private Notification notification;

    @BeforeEach
    void setUp() {
        notification = new Notification();
        notification.setNotificationId(1L);
        notification.setUserId(1L);
        notification.setMessage("Test message");
        notification.setType(NotificationType.COMMENT);
        notification.setIsRead(false);
    }

    // ── ADD ──
    @Test
    void add_returnsDto() {
        when(repository.save(any(Notification.class))).thenReturn(notification);

        NotificationResponseDto result = service.addNotification(notification);

        assertThat(result.getMessage()).isEqualTo("Test message");
    }

    // ── GET BY ID ──
    @Test
    void getById_returnsDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(notification));

        NotificationResponseDto result = service.getNotificationById(1L);

        assertThat(result.getNotificationId()).isEqualTo(1L);
    }

    // ── MARK AS READ ──
    @Test
    void markAsRead_setsTrue() {
        when(repository.findById(1L)).thenReturn(Optional.of(notification));
        when(repository.save(any(Notification.class))).thenReturn(notification);

        NotificationResponseDto result = service.markAsRead(1L);

        assertThat(result).isNotNull();
        verify(repository).save(notification);
    }

    // ── DELETE ──
    @Test
    void delete_ok() {
        when(repository.existsById(1L)).thenReturn(true);

        service.deleteNotification(1L);

        verify(repository).deleteById(1L);
    }

    // ── UNREAD COUNT ──
    @Test
    void countUnread_returnsValue() {
        when(repository.countByUserIdAndIsRead(1L, false)).thenReturn(5L);

        long result = service.countUnreadForUser(1L);

        assertThat(result).isEqualTo(5L);
    }
}