package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @InjectMocks
    private NotificationService service;

    private Notification notification;

    @BeforeEach
    void setUp() {
        notification = new Notification();
        notification.setUserId(1L);
        notification.setMessage("You have a new message");
        notification.setType("COMMENT");
    }

    // ── addNotification ───────────────────────────────────────────────────────

    @Test
    void addNotification_savesAndReturnsNotification() {
        when(repository.save(notification)).thenReturn(notification);

        Notification result = service.addNotification(notification);

        assertThat(result).isEqualTo(notification);
        verify(repository).save(notification);
    }

    // ── getNotificationById ───────────────────────────────────────────────────

    @Test
    void getNotificationById_returnsNotificationWhenFound() {
        when(repository.findById(1L)).thenReturn(Optional.of(notification));

        Notification result = service.getNotificationById(1L);

        assertThat(result).isEqualTo(notification);
    }

    @Test
    void getNotificationById_throwsWhenNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getNotificationById(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }

    // ── getAllForUser ──────────────────────────────────────────────────────────

    @Test
    void getAllForUser_returnsAllUserNotifications() {
        when(repository.findByUserId(1L)).thenReturn(List.of(notification));

        List<Notification> result = service.getAllForUser(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo(1L);
    }

    @Test
    void getAllForUser_returnsEmptyWhenNoNotifications() {
        when(repository.findByUserId(99L)).thenReturn(List.of());

        assertThat(service.getAllForUser(99L)).isEmpty();
    }

    // ── getUnreadForUser ──────────────────────────────────────────────────────

    @Test
    void getUnreadForUser_returnsOnlyUnread() {
        when(repository.findByUserIdAndIsRead(1L, false)).thenReturn(List.of(notification));

        List<Notification> result = service.getUnreadForUser(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getIsRead()).isFalse();
    }

    @Test
    void getUnreadForUser_returnsEmptyWhenAllRead() {
        when(repository.findByUserIdAndIsRead(1L, false)).thenReturn(List.of());

        assertThat(service.getUnreadForUser(1L)).isEmpty();
    }

    // ── countUnreadForUser ────────────────────────────────────────────────────

    @Test
    void countUnreadForUser_returnsCorrectCount() {
        when(repository.countByUserIdAndIsRead(1L, false)).thenReturn(1L);

        long count = service.countUnreadForUser(1L);

        assertThat(count).isEqualTo(1L);
    }

    @Test
    void countUnreadForUser_returnsZeroWhenNone() {
        when(repository.countByUserIdAndIsRead(1L, false)).thenReturn(0L);

        assertThat(service.countUnreadForUser(1L)).isZero();
    }

    // ── markAsRead ────────────────────────────────────────────────────────────

    @Test
    void markAsRead_setsIsReadTrueAndSaves() {
        when(repository.findById(1L)).thenReturn(Optional.of(notification));
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Notification result = service.markAsRead(1L);

        assertThat(result.getIsRead()).isTrue();
        verify(repository).save(notification);
    }

    @Test
    void markAsRead_throwsWhenNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markAsRead(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }

    // ── markAllAsReadForUser ──────────────────────────────────────────────────

    @Test
    void markAllAsReadForUser_marksAllUnreadAsRead() {
        Notification second = new Notification();
        second.setUserId(1L);
        second.setMessage("You have a new message - second notification");
        notification.setType("COMMENT");

        when(repository.findByUserIdAndIsRead(1L, false)).thenReturn(List.of(notification, second));
        when(repository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<Notification> result = service.markAllAsReadForUser(1L);

        assertThat(result).allMatch(Notification::getIsRead);
        verify(repository).saveAll(anyList());
    }

    @Test
    void markAllAsReadForUser_returnsEmptyWhenNoneUnread() {
        when(repository.findByUserIdAndIsRead(1L, false)).thenReturn(List.of());
        when(repository.saveAll(List.of())).thenReturn(List.of());

        List<Notification> result = service.markAllAsReadForUser(1L);

        assertThat(result).isEmpty();
    }

    // ── deleteNotification ────────────────────────────────────────────────────

    @Test
    void deleteNotification_deletesSuccessfully() {
        when(repository.existsById(1L)).thenReturn(true);

        service.deleteNotification(1L);

        verify(repository).deleteById(1L);
    }

    @Test
    void deleteNotification_throwsWhenNotFound() {
        when(repository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteNotification(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }
}