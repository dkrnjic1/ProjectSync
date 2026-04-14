package ba.etf.nwt.communicationservice.dto;

import java.time.LocalDateTime;

public class CommentResponseDto {

    private Long commentId;
    private Long projectId;
    private Long userId;
    private String userFullName;
    private String content;
    private LocalDateTime createdAt;

    public CommentResponseDto() {
    }

    public CommentResponseDto(Long commentId, Long projectId, Long userId,
                              String userFullName, String content, LocalDateTime createdAt) {
        this.commentId = commentId;
        this.projectId = projectId;
        this.userId = userId;
        this.userFullName = userFullName;
        this.content = content;
        this.createdAt = createdAt;
    }

    public Long getCommentId() {
        return commentId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUserFullName() {
        return userFullName;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCommentId(Long commentId) {
        this.commentId = commentId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public void setUserFullName(String userFullName) {
        this.userFullName = userFullName;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}