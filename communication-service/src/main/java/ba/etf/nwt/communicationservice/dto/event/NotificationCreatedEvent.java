package ba.etf.nwt.communicationservice.dto.event;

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
