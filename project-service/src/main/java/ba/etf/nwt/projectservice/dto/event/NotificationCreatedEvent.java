package ba.etf.nwt.projectservice.dto.event;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class NotificationCreatedEvent {

    private Long taskId;

    private Long userId;
}