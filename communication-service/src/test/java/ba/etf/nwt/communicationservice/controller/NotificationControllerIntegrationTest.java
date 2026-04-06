package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.entity.Notification;
import ba.etf.nwt.communicationservice.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NotificationController.class)
@Import(ObjectMapper.class)
class NotificationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @MockitoBean
    private NotificationService notificationService;

    private Notification notification;

    @BeforeEach
    void setUp() {
        notification = new Notification();
        notification.setNotificationId(1L);
        notification.setUserId(42L);
        notification.setMessage("You have a new message");
        notification.setType("COMMENT");
    }

    // ── GET /api/notifications/{id} ───────────────────────────────────────────

    @Test
    void getById_returns200WhenFound() throws Exception {
        when(notificationService.getNotificationById(1L)).thenReturn(notification);

        mockMvc.perform(get("/api/notifications/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId").value(1))
                .andExpect(jsonPath("$.message").value("You have a new message"))
                .andExpect(jsonPath("$.isRead").value(false));
    }

    @Test
    void getById_returns404WhenNotFound() throws Exception {
        when(notificationService.getNotificationById(99L)).thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(get("/api/notifications/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/notifications/user/{userId} ──────────────────────────────────

    @Test
    void getAllForUser_returns200WithList() throws Exception {
        when(notificationService.getAllForUser(42L)).thenReturn(List.of(notification));

        mockMvc.perform(get("/api/notifications/user/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(42))
                .andExpect(jsonPath("$[0].message").value("You have a new message"));
    }

    @Test
    void getAllForUser_returns200WithEmptyList() throws Exception {
        when(notificationService.getAllForUser(99L)).thenReturn(List.of());

        mockMvc.perform(get("/api/notifications/user/99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/notifications/user/{userId}/unread ────────────────────────────

    @Test
    void getUnreadForUser_returnsOnlyUnread() throws Exception {
        when(notificationService.getUnreadForUser(42L)).thenReturn(List.of(notification));

        mockMvc.perform(get("/api/notifications/user/42/unread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(false));
    }

    // ── GET /api/notifications/user/{userId}/unread/count ─────────────────────

    @Test
    void countUnreadForUser_returnsCount() throws Exception {
        when(notificationService.countUnreadForUser(42L)).thenReturn(5L);

        mockMvc.perform(get("/api/notifications/user/42/unread/count"))
                .andExpect(status().isOk())
                .andExpect(content().string("5"));
    }

    @Test
    void countUnreadForUser_returnsZeroWhenNone() throws Exception {
        when(notificationService.countUnreadForUser(42L)).thenReturn(0L);

        mockMvc.perform(get("/api/notifications/user/42/unread/count"))
                .andExpect(status().isOk())
                .andExpect(content().string("0"));
    }

    // ── POST /api/notifications ───────────────────────────────────────────────

    @Test
    void create_returns201WithCreatedNotification() throws Exception {
        when(notificationService.addNotification(any(Notification.class))).thenReturn(notification);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notification)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(1))
                .andExpect(jsonPath("$.message").value("You have a new message"));
    }

    @Test
    void create_returns400WhenBodyIsEmpty() throws Exception {
        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ── POST /api/notifications/mark-read/{id} ────────────────────────────────

    @Test
    void markAsRead_returns200WithUpdatedNotification() throws Exception {
        Notification readNotification = new Notification();
        readNotification.setNotificationId(1L);
        readNotification.setUserId(42L);
        readNotification.setMessage("You have a new message");
        readNotification.setType("COMMENT");
        readNotification.setIsRead(true);

        when(notificationService.markAsRead(1L)).thenReturn(readNotification);

        mockMvc.perform(post("/api/notifications/mark-read/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isRead").value(true));
    }

    @Test
    void markAsRead_returns404WhenNotFound() throws Exception {
        when(notificationService.markAsRead(99L)).thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(post("/api/notifications/mark-read/99"))
                .andExpect(status().isNotFound());
    }

    // ── POST /api/notifications/user/{userId}/mark-all-read ───────────────────

    @Test
    void markAllAsRead_returns200WithUpdatedList() throws Exception {
        Notification read = new Notification();
        read.setNotificationId(1L);
        read.setIsRead(true);

        when(notificationService.markAllAsReadForUser(42L)).thenReturn(List.of(read));

        mockMvc.perform(post("/api/notifications/user/42/mark-all-read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(true));
    }

    // ── DELETE /api/notifications/{id} ────────────────────────────────────────

    @Test
    void delete_returns204WhenDeleted() throws Exception {
        doNothing().when(notificationService).deleteNotification(1L);

        mockMvc.perform(delete("/api/notifications/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_returns404WhenNotFound() throws Exception {
        doThrow(new RuntimeException("Not found")).when(notificationService).deleteNotification(99L);

        mockMvc.perform(delete("/api/notifications/99"))
                .andExpect(status().isNotFound());
    }
}