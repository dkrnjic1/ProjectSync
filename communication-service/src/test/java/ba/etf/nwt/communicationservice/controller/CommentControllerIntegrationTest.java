package ba.etf.nwt.communicationservice.controller;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.exception.ResourceNotFoundException;
import ba.etf.nwt.communicationservice.service.CommentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.Map;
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

    @MockitoBean
    private CommentService commentService;

    private CommentResponseDto responseDto;
    private CommentResponseDto enrichedDto;
    private UserCache userCache;
    private Comment comment;

    @BeforeEach
    void setUp() {
        userCache = new UserCache(
                1L,
                "Alice Smith",
                "alice@example.com"
        );
        responseDto = new CommentResponseDto(
                1L, 1L, "Great update!", null, null, "Alice Smith");
        comment = new Comment();
        comment.setCommentId(1L);
        comment.setProjectId(1L);
        comment.setContent("Great update!");
        comment.setCreatedAt(LocalDateTime.now());
        comment.setUserCache(userCache);
        enrichedDto = new CommentResponseDto(
                1L, 1L, "Great update!", LocalDateTime.now(),
                "alice@example.com", "Alice Smith");
    }

    // ── GET /api/comments ─────────────────────────────────────────────────────

    @Test
    void getAll_returns200WithList() throws Exception {
        when(commentService.getAllComments()).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/comments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].commentId").value(1))
                .andExpect(jsonPath("$[0].content").value("Great update!"))
                .andExpect(jsonPath("$[0].projectId").value(1L));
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
        when(commentService.getCommentById(1L)).thenReturn(responseDto);

        mockMvc.perform(get("/api/comments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentId").value(1))
                .andExpect(jsonPath("$.content").value("Great update!"));
    }

    @Test
    void getById_returns404WhenNotFound() throws Exception {
        when(commentService.getCommentById(99L))
                .thenThrow(new RuntimeException("Comment not found: 99"));

        mockMvc.perform(get("/api/comments/99"))
                .andExpect(status().isNotFound());
    }

    // ── POST /api/comments ────────────────────────────────────────────────────

    @Test
    void create_returns201WithCreatedComment() throws Exception {
        when(commentService.addComment(any())).thenReturn(responseDto);

        String body = """
                {"content":"Great update!","projectId":10}
                """;

        mockMvc.perform(post("/api/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").value(1))
                .andExpect(jsonPath("$.content").value("Great update!"));
    }

    @Test
    void create_returns400WhenBodyMissesRequiredFields() throws Exception {
        mockMvc.perform(post("/api/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ── DELETE /api/comments/{id} ─────────────────────────────────────────────

    @Test
    void delete_returns204WhenSuccessful() throws Exception {
        doNothing().when(commentService).deleteComment(1L);

        mockMvc.perform(delete("/api/comments/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_returns404WhenNotFound() throws Exception {
        doThrow(new RuntimeException("Comment not found: 99"))
                .when(commentService).deleteComment(99L);

        mockMvc.perform(delete("/api/comments/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/comments/paginated ───────────────────────────────────────────

    @Test
    void getPaginated_returns200WithPageContent() throws Exception {
        Page<CommentResponseDto> page = new PageImpl<>(
                List.of(responseDto), PageRequest.of(0, 10), 1);
        when(commentService.getCommentsPaginated(0, 10, "id")).thenReturn(page);

        mockMvc.perform(get("/api/comments/paginated")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "id"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].commentId").value(1))
                .andExpect(jsonPath("$.content[0].content").value("Great update!"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void getPaginated_usesDefaultParamsWhenNoneProvided() throws Exception {
        Page<CommentResponseDto> page = new PageImpl<>(List.of());
        when(commentService.getCommentsPaginated(0, 10, "id")).thenReturn(page);

        mockMvc.perform(get("/api/comments/paginated"))
                .andExpect(status().isOk());

        verify(commentService).getCommentsPaginated(0, 10, "id");
    }

    @Test
    void getPaginated_forwardsCustomPageSizeAndSort() throws Exception {
        Page<CommentResponseDto> page = new PageImpl<>(List.of());
        when(commentService.getCommentsPaginated(2, 5, "author")).thenReturn(page);

        mockMvc.perform(get("/api/comments/paginated")
                        .param("page", "2")
                        .param("size", "5")
                        .param("sortBy", "author"))
                .andExpect(status().isOk());

        verify(commentService).getCommentsPaginated(2, 5, "author");
    }

    @Test
    void getPaginated_returns200WithEmptyPage() throws Exception {
        Page<CommentResponseDto> emptyPage = new PageImpl<>(List.of());
        when(commentService.getCommentsPaginated(0, 10, "id")).thenReturn(emptyPage);

        mockMvc.perform(get("/api/comments/paginated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    // ── GET /api/comments/project/{projectId}/paginated ───────────────────────

    @Test
    void getByProjectPaginated_returns200WithFilteredPage() throws Exception {
        Page<CommentResponseDto> page = new PageImpl<>(
                List.of(responseDto), PageRequest.of(0, 10), 1);
        when(commentService.getCommentsByProjectPaginated(10L, 0, 10, "id")).thenReturn(page);

        mockMvc.perform(get("/api/comments/project/10/paginated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].commentId").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(commentService).getCommentsByProjectPaginated(10L, 0, 10, "id");
    }

    @Test
    void getByProjectPaginated_returns200WithEmptyPageForUnknownProject() throws Exception {
        Page<CommentResponseDto> empty = new PageImpl<>(List.of());
        when(commentService.getCommentsByProjectPaginated(999L, 0, 10, "id")).thenReturn(empty);

        mockMvc.perform(get("/api/comments/project/999/paginated"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    // ── PATCH /api/comments/{id} ──────────────────────────────────────────────

    @Test
    void patch_returns200WithUpdatedContent() throws Exception {
        CommentResponseDto updated = new CommentResponseDto(
                1L, 1L, "Updated text", null, null, "Alice Smith");
        when(commentService.patchComment(eq(1L), anyMap())).thenReturn(updated);

        mockMvc.perform(patch("/api/comments/1")
                        .contentType("application/merge-patch+json")
                        .content("{\"content\":\"Updated text\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("Updated text"));
    }

    @Test
    void patch_returns200WithUpdatedAuthor() throws Exception {
        CommentResponseDto updated = new CommentResponseDto(
                1L, 1L, "Great update!", null, null, "Bob the Builder");
        when(commentService.patchComment(eq(1L), anyMap())).thenReturn(updated);

        mockMvc.perform(patch("/api/comments/1")
                        .contentType("application/merge-patch+json")
                        .content("{\"author\":\"bob\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userFullName").value("Bob the Builder"))
                .andExpect(jsonPath("$.content").value("Great update!"));
    }

    @Test
    void patch_returns400WhenServiceThrowsIllegalArgument() throws Exception {
        when(commentService.patchComment(eq(1L), anyMap()))
                .thenThrow(new IllegalArgumentException("content must not be blank"));

        mockMvc.perform(patch("/api/comments/1")
                        .contentType("application/merge-patch+json")
                        .content("{\"content\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void patch_returns404WhenNotFound() throws Exception {
        when(commentService.patchComment(eq(99L), anyMap()))
                .thenThrow(new ResourceNotFoundException("Comment not found: 99"));

        mockMvc.perform(patch("/api/comments/99")
                        .contentType("application/merge-patch+json")
                        .content("{\"content\":\"x\"}"))
                .andExpect(status().isNotFound());
    }

    // ── POST /api/comments/batch ──────────────────────────────────────────────

    @Test
    void createBatch_returns201WithAllCreatedComments() throws Exception {
        CommentResponseDto second = new CommentResponseDto(
                2L, 1L, "Second comment", null, null, "Bob the Builder");
        when(commentService.addCommentsBatch(any())).thenReturn(List.of(responseDto, second));

        String body = """
                [
                  {"projectId":1, "userCache": {"userId": 1, "fullName": "Alice Smith", "email": "alice@example.com"}, "content": "Great update!"},
                  {"projectId":1, "userCache": {"userId": 1, "fullName": "Alice Smith", "email": "alice@example.com"}, "content": "Second comment"}
                ]
                """;

        mockMvc.perform(post("/api/comments/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].commentId").value(1))
                .andExpect(jsonPath("$[1].commentId").value(2))
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void createBatch_returns400WhenServiceThrowsIllegalArgument() throws Exception {
        when(commentService.addCommentsBatch(any()))
                .thenThrow(new IllegalArgumentException("All comments must have non-blank content"));

        String body = """
                [
                   {
                     "projectId": 10,
                     "userCache": {
                       "userId": 1,
                       "fullName": "Alice Smith",
                       "email": "alice@example.com"
                     },
                     "content": ""
                   }
                 ]
                """;

        mockMvc.perform(post("/api/comments/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    // ── GET /api/comments/{id}/enriched ──────────────────────────────────────

    @Test
    void getEnriched_returns200WithUserCacheFields() throws Exception {
        when(commentService.getCommentWithUserInfo(1L)).thenReturn(enrichedDto);

        mockMvc.perform(get("/api/comments/1/enriched"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commentId").value(1))
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.userFullName").value("Alice Smith"));
    }

    @Test
    void getEnriched_returns200WithNullEnrichmentWhenNoCachedUser() throws Exception {
        when(commentService.getCommentWithUserInfo(1L)).thenReturn(responseDto);

        mockMvc.perform(get("/api/comments/1/enriched"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void getEnriched_returns404WhenCommentNotFound() throws Exception {
        when(commentService.getCommentWithUserInfo(99L))
                .thenThrow(new ResourceNotFoundException("Comment not found: 99"));

        mockMvc.perform(get("/api/comments/99/enriched"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/comments/project/{projectId}/enriched ────────────────────────

    @Test
    void getByProjectEnriched_returns200WithEnrichedList() throws Exception {
        when(commentService.getCommentsByProjectWithUserInfo(10L)).thenReturn(List.of(enrichedDto));

        mockMvc.perform(get("/api/comments/project/10/enriched"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("alice@example.com"))
                .andExpect(jsonPath("$[0].userFullName").value("Alice Smith"));
    }

    @Test
    void getByProjectEnriched_returns200WithEmptyList() throws Exception {
        when(commentService.getCommentsByProjectWithUserInfo(999L)).thenReturn(List.of());

        mockMvc.perform(get("/api/comments/project/999/enriched"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/comments/search ──────────────────────────────────────────────

    @Test
    void search_returns200WithMatchingComments() throws Exception {
        when(commentService.searchComments("great")).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/comments/search")
                        .param("keyword", "great"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("Great update!"));

        verify(commentService).searchComments("great");
    }

    @Test
    void search_returns200WithNoFilters() throws Exception {
        when(commentService.searchComments(null)).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/comments/search"))
                .andExpect(status().isOk());

        verify(commentService).searchComments(null);
    }

    @Test
    void search_returns200WithEmptyListWhenNoMatch() throws Exception {
        when(commentService.searchComments("xyz")).thenReturn(List.of());

        mockMvc.perform(get("/api/comments/search")
                        .param("keyword", "xyz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/comments/counts-per-project ──────────────────────────────────

    @Test
    void countsPerProject_returns200WithMap() throws Exception {
        when(commentService.getCommentCountsPerProject())
                .thenReturn(Map.of(10L, 3L, 20L, 7L));

        mockMvc.perform(get("/api/comments/counts-per-project"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.10").value(3))
                .andExpect(jsonPath("$.20").value(7));
    }

    @Test
    void countsPerProject_returns200WithEmptyMapWhenNoComments() throws Exception {
        when(commentService.getCommentCountsPerProject()).thenReturn(Map.of());

        mockMvc.perform(get("/api/comments/counts-per-project"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isMap());
    }
}