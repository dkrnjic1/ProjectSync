package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.service.CommentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;


@WebMvcTest(CommentController.class)
@Import(ObjectMapper.class)
class CommentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;


    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @MockitoBean
    private CommentService commentService;

    private Comment comment;

    @BeforeEach
    void setUp() {
        comment = new Comment();
        comment.setCommentId(1L);
        comment.setContent("Test comment");
        comment.setUserId(1L);
        comment.setProjectId(1L);
    }
// ── POST /api/comments ────────────────────────────────────────────────────

    @Test
    void create_returns201WithCreatedComment() throws Exception {
        when(commentService.addComment(any(Comment.class))).thenReturn(comment);

        mockMvc.perform(post("/api/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(comment)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").value(1))
                .andExpect(jsonPath("$.content").value("Test comment"));
    }

    @Test
    void create_returns400WhenBodyIsEmpty() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ── GET /api/comments ─────────────────────────────────────────────────────

    @Test
    void getAll_returns200WithListOfComments() throws Exception {
        when(commentService.getAllComments()).thenReturn(List.of(comment));

        mockMvc.perform(get("/api/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].commentId").value(1))
                .andExpect(jsonPath("$[0].content").value("Test comment"))
                .andExpect(jsonPath("$[0].userId").value(1));
    }

    @Test
    void getAll_returns200WithEmptyList() throws Exception {
        when(commentService.getAllComments()).thenReturn(List.of());

        mockMvc.perform(get("/api/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/comments/{id} ────────────────────────────────────────────────

    @Test
    void getById_returns200WhenFound() throws Exception {
        when(commentService.getCommentById(1L)).thenReturn(comment);

        mockMvc.perform(get("/api/comments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentId").value(1))
                .andExpect(jsonPath("$.content").value("Test comment"));
    }

    @Test
    void getById_returns404WhenNotFound() throws Exception {
        when(commentService.getCommentById(99L)).thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(get("/api/comments/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/comments/by-user/{userId} ──────────────────────────────────

    @Test
    void getByUser_returnsMatchingComments() throws Exception {
        when(commentService.getCommentsByUser(1L)).thenReturn(List.of(comment));

        mockMvc.perform(get("/api/comments/by-user/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value(1L));
    }

    // ── GET /api/comments/by-project/{projectId} ────────────────────────────────

    @Test
    void getByProject_returnsMatchingComments() throws Exception {
        when(commentService.getCommentsByProjectId(1L)).thenReturn(List.of(comment));

        mockMvc.perform(get("/api/comments/by-project/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectId").value(1));
    }

    // ── PUT /api/comments/{id} ────────────────────────────────────────────────

    @Test
    void update_returns200WithUpdatedComment() throws Exception {
        Comment updated = new Comment();
        updated.setContent("Updated content");
        updated.setUserId(1L);
        updated.setProjectId(1L);

        when(commentService.updateComment(eq(1L), any(Comment.class))).thenReturn(updated);

        mockMvc.perform(put("/api/comments/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated content"));
    }

    @Test
    void update_returns404WhenCommentNotFound() throws Exception {
        when(commentService.updateComment(eq(99L), any(Comment.class)))
                .thenThrow(new RuntimeException("Not found"));

        mockMvc.perform(put("/api/comments/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(comment)))
                .andExpect(status().isNotFound());
    }

    // ── DELETE /api/comments/{id} ─────────────────────────────────────────────

    @Test
    void delete_returns204WhenDeleted() throws Exception {
        doNothing().when(commentService).deleteComment(1L);

        mockMvc.perform(delete("/api/comments/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_returns404WhenNotFound() throws Exception {
        doThrow(new RuntimeException("Not found")).when(commentService).deleteComment(99L);

        mockMvc.perform(delete("/api/comments/99"))
                .andExpect(status().isNotFound());
    }
}