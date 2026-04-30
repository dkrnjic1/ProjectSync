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
    private NotificationResponseDto notificationDto;

    @BeforeEach
    void setUp() {
        notification = new Notification();
        notification.setNotificationId(1L);
        notification.setUserId(42L);
        notification.setMessage("You have a new message");
        notification.setType(NotificationType.COMMENT);
        notification.setIsRead(false);

        notificationDto = new NotificationResponseDto(
                1L,
                42L,
                "Test User",
                "You have a new message",
                NotificationType.COMMENT,
                false,
                LocalDateTime.now()
        );
    }

    // ── GET BY ID ──
    @Test
    void getById_returns200() throws Exception {
        when(notificationService.getNotificationById(1L))
                .thenReturn(notificationDto);

        mockMvc.perform(get("/api/notifications/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notificationId").value(1))
                .andExpect(jsonPath("$.message").value("You have a new message"));
    }

    // ── GET USER ──
    @Test
    void getAllForUser_returns200() throws Exception {
        when(notificationService.getAllForUser(42L))
                .thenReturn(List.of(notificationDto));

        mockMvc.perform(get("/api/notifications/user/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(42));
    }

    // ── UNREAD ──
    @Test
    void getUnread_returns200() throws Exception {
        when(notificationService.getUnreadForUser(42L))
                .thenReturn(List.of(notificationDto));

        mockMvc.perform(get("/api/notifications/user/42/unread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].isRead").value(false));
    }

    // ── COUNT ──
    @Test
    void countUnread_returnsValue() throws Exception {
        when(notificationService.countUnreadForUser(42L)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/user/42/unread/count"))
                .andExpect(status().isOk())
                .andExpect(content().string("3"));
    }

    // ── CREATE ──
    @Test
    void create_returns201() throws Exception {
        when(notificationService.addNotification(any(Notification.class)))
                .thenReturn(notificationDto);

        mockMvc.perform(post("/api/notifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(notification)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value(1));
    }

    // ── MARK READ ──
    @Test
    void markRead_returns200() throws Exception {
        when(notificationService.markAsRead(1L))
                .thenReturn(notificationDto);

        mockMvc.perform(post("/api/notifications/mark-read/1"))
                .andExpect(status().isOk());
    }

    // ── DELETE ──
    @Test
    void delete_returns204() throws Exception {
        doNothing().when(notificationService).deleteNotification(1L);

        mockMvc.perform(delete("/api/notifications/1"))
                .andExpect(status().isNoContent());
    }
}