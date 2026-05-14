package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.repository.NotificationRepository;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import ba.etf.nwt.communicationservice.repository.UserCacheRepository;
import ba.etf.nwt.communicationservice.scheduler.UserCacheSyncScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserCacheRepository userCacheRepository;

    @Mock
    private ProjectCacheRepository projectCacheRepository;

    @Mock
    private UserCacheSyncScheduler userCacheScheduler;

    @Mock
    private UserCacheService userCacheService;

    @Mock
    private ProjectCacheService projectCacheService;

    @InjectMocks
    private NotificationService notificationService;

    private Notification notification;
    private UserCache userCache;
    private ProjectCache projectCache;

    @BeforeEach
    void setUp() {
        projectCache = new ProjectCache(10L, "Alpha Project", 3L, 4L, LocalDateTime.now());

        userCache = new UserCache();
        userCache.setUserId(5L);
        userCache.setEmail("alice@example.com");
        userCache.setFullName("Alice Smith");

        notification = new Notification();
        notification.setNotificationId(1L);
        notification.setUserId(5L);
        notification.setProjectId(10L);
        notification.setType(NotificationType.COMMENT);
        notification.setMessage("Test message");
        notification.setType(NotificationType.COMMENT);
        notification.setIsRead(false);
    }

    // ── ADD ──
    @Test
    void add_returnsDto() {
        when(notificationRepository.save(any(Notification.class))).thenReturn(notification);

        NotificationResponseDto result = notificationService.addNotification(notification);

        assertThat(result.getMessage()).isEqualTo("Test message");
    }

    // ── GET BY ID ──
    @Test
    void getById_returnsDto() {
        when(notificationRepository.findById(1L)).thenReturn(Optional.of(notification));

        NotificationResponseDto result = notificationService.getNotificationById(1L);

        assertThat(result.getId()).isEqualTo(1L);
    }

    // ── MARK AS READ ──
    @Test
    void markAsRead_setsTrue() {
        when(notificationRepository.findById(1L)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(any(Notification.class))).thenReturn(notification);

        NotificationResponseDto result = notificationService.markAsRead(1L);

        assertThat(result).isNotNull();
        verify(notificationRepository).save(notification);
    }

    // ── DELETE ──
    @Test
    void delete_ok() {
        when(notificationRepository.existsById(1L)).thenReturn(true);

        notificationService.deleteNotification(1L);

        verify(notificationRepository).deleteById(1L);
    }

    // ── UNREAD COUNT ──
    @Test
    void countUnread_returnsValue() {
        when(notificationRepository.countByUserIdAndIsRead(1L, false)).thenReturn(5L);

        long result = notificationService.countUnreadForUser(1L);

        assertThat(result).isEqualTo(5L);
    }

    // ── Title builder (static — tested directly) ──────────────────────────────

    @Test
    void buildTitle_commentType_includesProjectName() {
        String title = NotificationService.buildTitle(NotificationType.COMMENT, "Alpha Project");
        assertThat(title).isEqualTo("New comment on Alpha Project");
    }

    @Test
    void buildTitle_taskAssignment_includesProjectName() {
        String title = NotificationService.buildTitle(NotificationType.TASK_ASSIGNMENT, "Beta Sprint");
        assertThat(title).isEqualTo("New task for you on Beta Sprint");
    }

    @Test
    void buildTitle_projectActivity_includesProjectName() {
        String title = NotificationService.buildTitle(NotificationType.PROJECT_ACTIVITY, "Gamma Release");
        assertThat(title).isEqualTo("New activity on Gamma Release");
    }

    @Test
    void buildTitle_usesUnknownProjectWhenNameIsNull() {
        String title = NotificationService.buildTitle(NotificationType.COMMENT, null);
        assertThat(title).isEqualTo("New comment on Unknown project");
    }

    // ── Entity graph enrichment — getAllForUser ────────────────────────────────

    @Test
    void getAllForUser_returnsEnrichedDtosWithProjectName() {
        notification.setProjectCacheForTest(projectCache);
        notification.setUserCacheForTest(userCache);
        when(notificationRepository.findAllForUserWithCaches(5L)).thenReturn(List.of(notification));

        List<NotificationResponseDto> result = notificationService.getAllForUser(5L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectName()).isEqualTo("Alpha Project");
        assertThat(result.get(0).getTitle()).isEqualTo("New comment on Alpha Project");
        verify(notificationRepository).findAllForUserWithCaches(5L);
    }

    @Test
    void getAllForUser_fallsBackToRepoWhenGraphAssociationIsNull() {
        // Entity graph associations are null (simulates non-graph call path)
        when(notificationRepository.findAllForUserWithCaches(5L)).thenReturn(List.of(notification));
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(projectCache));
        when(userCacheRepository.findByUserId(5L)).thenReturn(Optional.of(userCache));

        List<NotificationResponseDto> result = notificationService.getAllForUser(5L);

        assertThat(result.get(0).getProjectName()).isEqualTo("Alpha Project");
        assertThat(result.get(0).getTitle()).isEqualTo("New comment on Alpha Project");
    }

    @Test
    void getAllForUser_returnsEmptyListWhenNoNotifications() {
        when(notificationRepository.findAllForUserWithCaches(99L)).thenReturn(List.of());

        assertThat(notificationService.getAllForUser(99L)).isEmpty();
    }

    // ── Filter: read / unread ─────────────────────────────────────────────────

    @Test
    void getByReadStatus_returnsOnlyUnread() {
        notification.setProjectCacheForTest(projectCache);
        notification.setUserCacheForTest(userCache);
        when(notificationRepository.findByUserIdAndIsReadWithCaches(5L, false))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result = notificationService.getByReadStatus(5L, false);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getIsRead()).isFalse();
        verify(notificationRepository).findByUserIdAndIsReadWithCaches(5L, false);
    }

    @Test
    void getByReadStatus_returnsOnlyRead() {
        notification.setIsRead(true);
        notification.setProjectCacheForTest(projectCache);
        notification.setUserCacheForTest(userCache);
        when(notificationRepository.findByUserIdAndIsReadWithCaches(5L, true))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result = notificationService.getByReadStatus(5L, true);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getIsRead()).isTrue();
    }

    @Test
    void getByReadStatus_returnsEmptyWhenAllRead() {
        when(notificationRepository.findByUserIdAndIsReadWithCaches(5L, false))
                .thenReturn(List.of());

        assertThat(notificationService.getByReadStatus(5L, false)).isEmpty();
    }

    // ── Filter: notification type ─────────────────────────────────────────────

    @Test
    void getByType_returnsOnlyMatchingType() {
        notification.setProjectCacheForTest(projectCache);
        notification.setUserCacheForTest(userCache);
        when(notificationRepository.findByUserIdAndTypeWithCaches(5L, NotificationType.COMMENT))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result = notificationService.getByType(5L, NotificationType.COMMENT);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getType()).isEqualTo(NotificationType.COMMENT);
        verify(notificationRepository).findByUserIdAndTypeWithCaches(5L, NotificationType.COMMENT);
    }

    @Test
    void getByType_returnsEmptyWhenNoMatchingNotifications() {
        when(notificationRepository.findByUserIdAndTypeWithCaches(5L, NotificationType.TASK_ASSIGNMENT))
                .thenReturn(List.of());

        assertThat(notificationService.getByType(5L, NotificationType.TASK_ASSIGNMENT)).isEmpty();
    }

    @Test
    void getByType_titleReflectsTypeCorrectly() {
        Notification taskNotif = new Notification();
        taskNotif.setNotificationId(2L);
        taskNotif.setUserId(5L);
        taskNotif.setProjectId(10L);
        taskNotif.setType(NotificationType.TASK_ASSIGNMENT);
        taskNotif.setMessage("New task assigned");
        taskNotif.setIsRead(false);
        taskNotif.setProjectCacheForTest(projectCache);
        taskNotif.setUserCacheForTest(userCache);

        when(notificationRepository.findByUserIdAndTypeWithCaches(5L, NotificationType.TASK_ASSIGNMENT))
                .thenReturn(List.of(taskNotif));

        List<NotificationResponseDto> result = notificationService.getByType(5L, NotificationType.TASK_ASSIGNMENT);

        assertThat(result.get(0).getTitle()).isEqualTo("New task for you on Alpha Project");
    }

    // ── Filter: project ───────────────────────────────────────────────────────

    @Test
    void getByProject_returnsNotificationsForProject() {
        notification.setProjectCacheForTest(projectCache);
        notification.setUserCacheForTest(userCache);
        when(notificationRepository.findByUserIdAndProjectIdWithCaches(5L, 10L))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result = notificationService.getByProject(5L, 10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
        assertThat(result.get(0).getProjectName()).isEqualTo("Alpha Project");
        verify(notificationRepository).findByUserIdAndProjectIdWithCaches(5L, 10L);
    }

    // ── Combined optional filter ───────────────────────────────────────────────

    @Test
    void getFiltered_passesAllParamsToRepository() {
        notification.setProjectCacheForTest(projectCache);
        notification.setUserCacheForTest(userCache);
        when(notificationRepository.findByUserIdFiltered(5L, NotificationType.COMMENT, false, 10L))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result = notificationService.getFiltered(
                5L, NotificationType.COMMENT, false, 10L);

        assertThat(result).hasSize(1);
        verify(notificationRepository).findByUserIdFiltered(5L, NotificationType.COMMENT, false, 10L);
    }

    @Test
    void getFiltered_passesNullsWhenNoFiltersProvided() {
        when(notificationRepository.findByUserIdFiltered(5L, null, null, null))
                .thenReturn(List.of(notification));
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(projectCache));
        when(userCacheRepository.findByUserId(5L)).thenReturn(Optional.of(userCache));

        List<NotificationResponseDto> result = notificationService.getFiltered(5L, null, null, null);

        assertThat(result).hasSize(1);
        verify(notificationRepository).findByUserIdFiltered(5L, null, null, null);
    }

    @Test
    void getFiltered_returnsEmptyWhenNothingMatches() {
        when(notificationRepository.findByUserIdFiltered(5L, NotificationType.PROJECT_ACTIVITY, true, 99L))
                .thenReturn(List.of());

        assertThat(notificationService.getFiltered(5L, NotificationType.PROJECT_ACTIVITY, true, 99L))
                .isEmpty();
    }

    // ── Batch send ────────────────────────────────────────────────────────────

    @Test
    void sendBatchNotifications_createsOneNotificationPerUserId() {
        doNothing().when(projectCacheService).syncProject(10L);
        doNothing().when(userCacheScheduler).cacheUserIfAbsent(anyLong());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification saved = inv.getArgument(0);
            saved.setNotificationId((long) (Math.random() * 1000));
            return saved;
        });
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(projectCache));
        when(userCacheRepository.findByUserId(anyLong())).thenReturn(Optional.of(userCache));

        List<NotificationResponseDto> result = notificationService.sendBatchNotifications(
                "Deployment complete", List.of(5L, 6L, 7L), NotificationType.PROJECT_ACTIVITY, 10L);

        assertThat(result).hasSize(3);
        verify(notificationRepository, times(3)).save(any(Notification.class));
        verify(userCacheScheduler, times(3)).cacheUserIfAbsent(anyLong());
        verify(projectCacheService).syncProject(10L);
    }

    @Test
    void sendBatchNotifications_eachNotificationHasCorrectTypeAndProjectId() {
        doNothing().when(projectCacheService).syncProject(10L);
        doNothing().when(userCacheScheduler).cacheUserIfAbsent(anyLong());
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(projectCache));
        when(userCacheRepository.findByUserId(anyLong())).thenReturn(Optional.empty());

        notificationService.sendBatchNotifications(
                "New comment", List.of(5L), NotificationType.COMMENT, 10L);

        verify(notificationRepository).save(argThat(n ->
                n.getType() == NotificationType.COMMENT &&
                        n.getProjectId().equals(10L) &&
                        !n.getIsRead()
        ));
    }

    @Test
    void sendBatchNotifications_throwsOnBlankMessage() {
        assertThatThrownBy(() -> notificationService.sendBatchNotifications(
                "  ", List.of(5L), NotificationType.COMMENT, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    void sendBatchNotifications_throwsOnEmptyUserIdList() {
        assertThatThrownBy(() -> notificationService.sendBatchNotifications(
                "Hello", List.of(), NotificationType.COMMENT, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("recipient");
    }

    // ── Bulk mark-as-read ─────────────────────────────────────────────────────

    @Test
    void bulkMarkAsReadForUser_returnsCountOfUpdatedRows() {
        when(notificationRepository.bulkMarkAsReadForUser(5L)).thenReturn(4);

        int updated = notificationService.bulkMarkAsReadForUser(5L);

        assertThat(updated).isEqualTo(4);
        verify(notificationRepository).bulkMarkAsReadForUser(5L);
    }

    @Test
    void bulkMarkAsReadForUser_returnsZeroWhenNoneUnread() {
        when(notificationRepository.bulkMarkAsReadForUser(5L)).thenReturn(0);

        assertThat(notificationService.bulkMarkAsReadForUser(5L)).isZero();
    }

    // ── Transactional cross-repo remove ───────────────────────────────────────

    @Test
    void removeUserAndNotifications_deletesNotificationsAndEvictsUserCache() {
        when(notificationRepository.findByUserId(5L)).thenReturn(List.of(notification));
        doNothing().when(notificationRepository).deleteAll(anyList());
        when(userCacheRepository.findByUserId(5L)).thenReturn(Optional.of(userCache));
        doNothing().when(userCacheRepository).delete(userCache);

        notificationService.removeUserAndNotifications(5L);

        verify(notificationRepository).deleteAll(List.of(notification));
        verify(userCacheRepository).delete(userCache);
    }

    @Test
    void removeUserAndNotifications_stillDeletesNotificationsWhenUserCacheAbsent() {
        when(notificationRepository.findByUserId(5L)).thenReturn(List.of(notification));
        doNothing().when(notificationRepository).deleteAll(anyList());
        when(userCacheRepository.findByUserId(5L)).thenReturn(Optional.empty());

        notificationService.removeUserAndNotifications(5L);

        verify(notificationRepository).deleteAll(List.of(notification));
        verify(userCacheRepository, never()).delete(any());
    }

    @Test
    void removeUserAndNotifications_doesNothingWhenNoNotificationsExist() {

        when(notificationRepository.findByUserId(99L))
                .thenReturn(List.of());

        when(userCacheRepository.findByUserId(99L))
                .thenReturn(Optional.empty());

        notificationService.removeUserAndNotifications(99L);

        verify(notificationRepository, never()).deleteAll(any());
    }

    // ── Unread counts grouped by user ─────────────────────────────────────────

    @Test
    void getUnreadCountsAllUsers_returnsCorrectMap() {
        when(notificationRepository.countUnreadGroupedByUser()).thenReturn(
                List.of(new Object[]{5L, 3L}, new Object[]{6L, 1L}));

        Map<Long, Long> result = notificationService.getUnreadCountsAllUsers();

        assertThat(result).containsEntry(5L, 3L).containsEntry(6L, 1L);
    }

    @Test
    void getUnreadCountsAllUsers_returnsEmptyMapWhenNoUnread() {
        when(notificationRepository.countUnreadGroupedByUser()).thenReturn(List.of());

        assertThat(notificationService.getUnreadCountsAllUsers()).isEmpty();
    }


}