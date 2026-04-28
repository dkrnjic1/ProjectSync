package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.service.CommentService;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CommentController.class)
class CommentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @MockitoBean
    private CommentService commentService;

    private Comment comment;
    private CommentResponseDto commentDto;

    @BeforeEach
    void setUp() {
        comment = new Comment();
        comment.setCommentId(1L);
        comment.setContent("Test comment");
        comment.setUserId(1L);
        comment.setProjectId(1L);

        commentDto = new CommentResponseDto(
                1L,
                1L,
                1L,
                "Test User",
                "Test comment",
                LocalDateTime.now()
        );
    }

    // ── POST ──
    @Test
    void create_returns201() throws Exception {
        when(commentService.addComment(any(Comment.class))).thenReturn(commentDto);

        mockMvc.perform(post("/api/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(comment)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").value(1))
                .andExpect(jsonPath("$.content").value("Test comment"));
    }

    // ── GET ALL ──
    @Test
    void getAll_returns200() throws Exception {
        when(commentService.getAllComments()).thenReturn(List.of(commentDto));

        mockMvc.perform(get("/api/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].commentId").value(1))
                .andExpect(jsonPath("$[0].content").value("Test comment"));
    }

    // ── GET BY ID ──
    @Test
    void getById_returns200() throws Exception {
        when(commentService.getCommentById(1L)).thenReturn(commentDto);

        mockMvc.perform(get("/api/comments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentId").value(1));
    }

    @Test
    void getById_returns404() throws Exception {
        when(commentService.getCommentById(99L))
                .thenThrow(new RuntimeException());

        mockMvc.perform(get("/api/comments/99"))
                .andExpect(status().isNotFound());
    }

    // ── UPDATE ──
    @Test
    void update_returns200() throws Exception {
        when(commentService.updateComment(eq(1L), any(Comment.class)))
                .thenReturn(commentDto);

        mockMvc.perform(put("/api/comments/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(comment)))
                .andExpect(status().isOk());
    }

    // ── DELETE ──
    @Test
    void delete_returns204() throws Exception {
        doNothing().when(commentService).deleteComment(1L);

        mockMvc.perform(delete("/api/comments/1"))
                .andExpect(status().isNoContent());
    }
}