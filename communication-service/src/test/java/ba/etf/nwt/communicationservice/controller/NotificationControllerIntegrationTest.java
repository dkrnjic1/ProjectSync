package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.NotificationResponseDto;
import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import ba.etf.nwt.communicationservice.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
class NotificationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @MockitoBean
    private NotificationService notificationService;

    private Notification notification;
    private NotificationResponseDto commentDto;
    private NotificationResponseDto taskDto;
    private NotificationResponseDto readDto;

    @BeforeEach
    void setUp() {
        commentDto = new NotificationResponseDto(
                1L, 5L, 10L,
                NotificationType.COMMENT,
                "New comment on Alpha Project",
                "Someone commented on your task",
                false,
                "Alpha Project",
                "Alice Smith");

        taskDto = new NotificationResponseDto(
                2L, 5L, 10L,
                NotificationType.TASK_ASSIGNMENT,
                "New task for you on Alpha Project",
                "You have been assigned a task",
                false,
                "Alpha Project",
                "Alice Smith");

        readDto = new NotificationResponseDto(
                3L, 5L, 10L,
                NotificationType.PROJECT_ACTIVITY,
                "New activity on Alpha Project",
                "Project status changed",
                true,
                "Alpha Project",
                "Alice Smith");

        notification = new Notification();
        notification.setNotificationId(1L);
        notification.setUserId(42L);
        notification.setProjectId(1L);
        notification.setMessage("You have a new message");
        notification.setType(NotificationType.COMMENT);
        notification.setIsRead(false);
    }

    // ── GET BY ID ──
    @Test
    void getById_returns200() throws Exception {
        when(notificationService.getNotificationById(1L))
                .thenReturn(commentDto);

        mockMvc.perform(get("/api/notifications/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.message").value("Someone commented on your task"));
    }

    // ── UNREAD ──
    @Test
    void getUnread_returns200() throws Exception {
        when(notificationService.getUnreadForUser(5L))
                .thenReturn(List.of(commentDto));

        mockMvc.perform(get("/api/notifications/user/5/unread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(false));
    }

    // ── COUNT ──
    @Test
    void countUnread_returnsValue() throws Exception {
        when(notificationService.countUnreadForUser(5L)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/user/5/unread/count"))
                .andExpect(status().isOk())
                .andExpect(content().string("3"));
    }

    // ── CREATE ──
    @Test
    void create_returns201() throws Exception {
        when(notificationService.addNotification(any(Notification.class)))
                .thenReturn(commentDto);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notification)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    // ── MARK READ ──
    @Test
    void markRead_returns200() throws Exception {
        when(notificationService.markAsRead(5L))
                .thenReturn(commentDto);

        mockMvc.perform(post("/api/notifications/mark-read/5"))
                .andExpect(status().isOk());
    }

    // ── DELETE ──
    @Test
    void delete_returns204() throws Exception {
        doNothing().when(notificationService).deleteNotification(5L);

        mockMvc.perform(delete("/api/notifications/5"))
                .andExpect(status().isNoContent());
    }
    // ── GET /api/notifications/user/{userId} ──────────────────────────────────

    @Test
    void getAllForUser_returns200WithEnrichedList() throws Exception {
        when(notificationService.getAllForUser(5L)).thenReturn(List.of(commentDto, taskDto));

        mockMvc.perform(get("/api/notifications/user/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("New comment on Alpha Project"))
                .andExpect(jsonPath("$[0].recipientFullName").value("Alice Smith"))
                .andExpect(jsonPath("$[0].projectName").value("Alpha Project"))
                .andExpect(jsonPath("$[1].type").value("TASK_ASSIGNMENT"));
    }

    @Test
    void getAllForUser_returns200WithEmptyList() throws Exception {
        when(notificationService.getAllForUser(99L)).thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/user/99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/notifications/user/{userId}/filter?isRead=false ─────────────

    @Test
    void getByReadStatus_returnsUnreadNotifications() throws Exception {
        when(notificationService.getByReadStatus(5L, false))
                .thenReturn(List.of(commentDto, taskDto));

        mockMvc.perform(get("/api/notifications/user/5/filter")
                        .param("isRead", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].isRead").value(false))
                .andExpect(jsonPath("$[1].isRead").value(false));

        verify(notificationService).getByReadStatus(5L, false);
    }

    @Test
    void getByReadStatus_returnsReadNotifications() throws Exception {
        when(notificationService.getByReadStatus(5L, true)).thenReturn(List.of(readDto));

        mockMvc.perform(get("/api/notifications/user/5/filter")
                        .param("isRead", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(true));

        verify(notificationService).getByReadStatus(5L, true);
    }

    @Test
    void getByReadStatus_returns400WhenIsReadParamMissing() throws Exception {
        mockMvc.perform(get("/api/notifications/user/5/filter"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getByReadStatus_returns200WithEmptyListWhenNone() throws Exception {
        when(notificationService.getByReadStatus(5L, false)).thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/user/5/filter")
                        .param("isRead", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
// ── GET /api/notifications/user/{userId}/type/{type} ─────────────────────

    @Test
    void getByType_returnsOnlyCommentNotifications() throws Exception {
        when(notificationService.getByType(5L, NotificationType.COMMENT))
                .thenReturn(List.of(commentDto));

        mockMvc.perform(get("/api/notifications/user/5/type/COMMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("COMMENT"))
                .andExpect(jsonPath("$[0].title").value("New comment on Alpha Project"));

        verify(notificationService).getByType(5L, NotificationType.COMMENT);
    }

    @Test
    void getByType_returnsOnlyTaskAssignmentNotifications() throws Exception {
        when(notificationService.getByType(5L, NotificationType.TASK_ASSIGNMENT))
                .thenReturn(List.of(taskDto));

        mockMvc.perform(get("/api/notifications/user/5/type/TASK_ASSIGNMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("TASK_ASSIGNMENT"))
                .andExpect(jsonPath("$[0].title").value("New task for you on Alpha Project"));
    }

    @Test
    void getByType_returns400WhenTypeIsInvalid() throws Exception {
        mockMvc.perform(get("/api/notifications/user/5/type/INVALID_TYPE"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getByType_returns200WithEmptyListWhenNone() throws Exception {
        when(notificationService.getByType(5L, NotificationType.PROJECT_ACTIVITY))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/user/5/type/PROJECT_ACTIVITY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/notifications/user/{userId}/project/{projectId} ─────────────

    @Test
    void getByProject_returnsNotificationsForProject() throws Exception {
        when(notificationService.getByProject(5L, 10L)).thenReturn(List.of(commentDto, taskDto));

        mockMvc.perform(get("/api/notifications/user/5/project/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].projectId").value(10))
                .andExpect(jsonPath("$[0].projectName").value("Alpha Project"));

        verify(notificationService).getByProject(5L, 10L);
    }

    @Test
    void getByProject_returns200WithEmptyListWhenNone() throws Exception {
        when(notificationService.getByProject(5L, 999L)).thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/user/5/project/999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/notifications/user/{userId}/search ───────────────────────────

    @Test
    void getFiltered_withAllThreeParams() throws Exception {
        when(notificationService.getFiltered(5L, NotificationType.COMMENT, false, 10L))
                .thenReturn(List.of(commentDto));

        mockMvc.perform(get("/api/notifications/user/5/search")
                        .param("type", "COMMENT")
                        .param("isRead", "false")
                        .param("projectId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("COMMENT"))
                .andExpect(jsonPath("$[0].isRead").value(false))
                .andExpect(jsonPath("$[0].projectId").value(10));

        verify(notificationService).getFiltered(5L, NotificationType.COMMENT, false, 10L);
    }

    @Test
    void getFiltered_withOnlyTypeParam() throws Exception {
        when(notificationService.getFiltered(5L, NotificationType.TASK_ASSIGNMENT, null, null))
                .thenReturn(List.of(taskDto));

        mockMvc.perform(get("/api/notifications/user/5/search")
                        .param("type", "TASK_ASSIGNMENT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("TASK_ASSIGNMENT"));

        verify(notificationService).getFiltered(5L, NotificationType.TASK_ASSIGNMENT, null, null);
    }

    @Test
    void getFiltered_withOnlyIsReadParam() throws Exception {
        when(notificationService.getFiltered(5L, null, true, null))
                .thenReturn(List.of(readDto));

        mockMvc.perform(get("/api/notifications/user/5/search")
                        .param("isRead", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(true));

        verify(notificationService).getFiltered(5L, null, true, null);
    }

    @Test
    void getFiltered_withNoParamsReturnsAll() throws Exception {
        when(notificationService.getFiltered(5L, null, null, null))
                .thenReturn(List.of(commentDto, taskDto, readDto));

        mockMvc.perform(get("/api/notifications/user/5/search"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        verify(notificationService).getFiltered(5L, null, null, null);
    }

    @Test
    void getFiltered_returns200WithEmptyListWhenNothingMatches() throws Exception {
        when(notificationService.getFiltered(5L, NotificationType.COMMENT, true, 999L))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/user/5/search")
                        .param("type", "COMMENT")
                        .param("isRead", "true")
                        .param("projectId", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── POST /api/notifications/batch ─────────────────────────────────────────

    @Test
    void sendBatch_returns201WithAllCreatedNotifications() throws Exception {
        NotificationResponseDto forUser6 = new NotificationResponseDto(
                4L, 6L, 10L, NotificationType.COMMENT,
                "New comment on Alpha Project",
                "Someone commented", false,
                "Alpha Project", "Bob the Builder");

        when(notificationService.sendBatchNotifications(
                eq("Deployment complete"), eq(List.of(5L, 6L)), eq(NotificationType.PROJECT_ACTIVITY),
                eq(10L)))
                .thenReturn(List.of(commentDto, forUser6));

        String body = """
                {
                  "message": "Deployment complete",
                  "userIds": [5, 6],
                  "type": "PROJECT_ACTIVITY",
                  "projectId": 10
                }
                """;

        mockMvc.perform(post("/api/notifications/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].userId").value(5))
                .andExpect(jsonPath("$[1].userId").value(6));
    }

    @Test
    void sendBatch_returns400WhenServiceThrowsOnBlankMessage() throws Exception {
        when(notificationService.sendBatchNotifications(any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("Message must not be blank"));

        String body = """
                {"message":"","userIds":[5],"type":"COMMENT","projectId":10}
                """;

        mockMvc.perform(post("/api/notifications/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    // ── POST /api/notifications/user/{userId}/mark-all-read ───────────────────

    @Test
    void markAllRead_returns200WithUpdatedCount() throws Exception {
        when(notificationService.bulkMarkAsReadForUser(5L)).thenReturn(4);

        mockMvc.perform(post("/api/notifications/user/5/mark-all-read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(4));
    }

    @Test
    void markAllRead_returns200WithZeroWhenNoneUnread() throws Exception {
        when(notificationService.bulkMarkAsReadForUser(5L)).thenReturn(0);

        mockMvc.perform(post("/api/notifications/user/5/mark-all-read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.updated").value(0));
    }

    // ── DELETE /api/notifications/user/{userId}/all ───────────────────────────

    @Test
    void removeUserAndNotifications_returns204WhenSuccessful() throws Exception {
        doNothing().when(notificationService).removeUserAndNotifications(5L);

        mockMvc.perform(delete("/api/notifications/user/5/all"))
                .andExpect(status().isNoContent());

        verify(notificationService).removeUserAndNotifications(5L);
    }

    // ── GET /api/notifications/admin/unread-counts ────────────────────────────

    @Test
    void unreadCountsAllUsers_returns200WithMapOfUserIdToCount() throws Exception {
        when(notificationService.getUnreadCountsAllUsers())
                .thenReturn(Map.of(5L, 3L, 6L, 1L));

        mockMvc.perform(get("/api/notifications/admin/unread-counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.5").value(3))
                .andExpect(jsonPath("$.6").value(1));
    }

    @Test
    void unreadCountsAllUsers_returns200WithEmptyMapWhenNoUnread() throws Exception {
        when(notificationService.getUnreadCountsAllUsers()).thenReturn(Map.of());

        mockMvc.perform(get("/api/notifications/admin/unread-counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isMap());
    }

}