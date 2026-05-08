package ba.etf.nwt.communicationservice.dto;

import ba.etf.nwt.communicationservice.model.enums.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class NotificationResponseDto {

    private Long id;
    private Long userId;
    private Long projectId;
    private NotificationType type;
    private String title;       
    private String message;
    private Boolean isRead;
    // Enriched from ProjectCache
    private String projectName;
    // Enriched from UserCache
    private String recipientFullName;
}