package ba.etf.nwt.projectservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationFailedEvent {

    private Long taskId;

    private Long userId;

    private String reason;

    private int retryCount;
}