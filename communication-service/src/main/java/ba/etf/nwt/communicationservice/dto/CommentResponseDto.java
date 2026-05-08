package ba.etf.nwt.communicationservice.dto;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
@Data
public class CommentResponseDto {

    private Long commentId;
    private Long projectId;
    private String content;
    private LocalDateTime createdAt;
    private String email;
    private String userFullName;
}