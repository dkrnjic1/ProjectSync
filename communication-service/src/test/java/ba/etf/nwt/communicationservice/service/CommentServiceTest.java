package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.entity.UserCache;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.data.domain.*;

import java.util.Map;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository repository;

    @Mock
    private UserCacheService userCacheService;

    @InjectMocks
    private CommentService service;

    private Comment comment;
    private UserCache userCache;

    @BeforeEach
    void setUp() {
        userCache = new UserCache();
        userCache.setUserId(5L);
        userCache.setEmail("alice@example.com");
        userCache.setFullName("Alice Smith");

        comment = new Comment();
        comment.setCommentId(1L);
        comment.setProjectId(1L);
        comment.setContent("Test comment");
        comment.setUserCache(userCache);
    }

    // ── ADD COMMENT ──
    @Test
    void addComment_returnsDto() {
        when(repository.save(any(Comment.class))).thenReturn(comment);

        CommentResponseDto result = service.addComment(comment);

        assertThat(result.getContent()).isEqualTo("Test comment");
        assertThat(result.getCommentId()).isEqualTo(1L);

        verify(repository).save(comment);
    }

    // ── GET ALL ──
    @Test
    void getAll_returnsDtos() {
        when(repository.findAll()).thenReturn(List.of(comment));

        List<CommentResponseDto> result = service.getAllComments();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getContent()).isEqualTo("Test comment");
    }

    // ── GET BY ID ──
    @Test
    void getById_returnsDto() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));

        CommentResponseDto result = service.getCommentById(1L);

        assertThat(result.getCommentId()).isEqualTo(1L);
    }

    @Test
    void getById_throws() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCommentById(99L))
                .isInstanceOf(RuntimeException.class);
    }

    // ── UPDATE ──
    @Test
    void update_returnsDto() {
        Comment updated = new Comment();
        updated.setContent("new content");

        when(repository.findById(1L)).thenReturn(Optional.of(comment));
        when(repository.save(any(Comment.class))).thenReturn(comment);

        CommentResponseDto result = service.updateComment(1L, updated);

        assertThat(result).isNotNull();
        verify(repository).save(comment);
    }

    // ── DELETE ──
    @Test
    void delete_ok() {
        when(repository.existsById(1L)).thenReturn(true);

        service.deleteComment(1L);

        verify(repository).deleteById(1L);
    }

    // Pagination & sorting ───────────────────────────────────

    @Test
    void getCommentsPaginated_returnsPageOfDtos() {
        Page<Comment> page = new PageImpl<>(List.of(comment), PageRequest.of(0, 10), 1);
        when(repository.findAllPaginated(any(Pageable.class))).thenReturn(page);

        Page<CommentResponseDto> result = service.getCommentsPaginated(0, 10, "id");

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getCommentId()).isEqualTo(1L);
        assertThat(result.getContent().get(0).getProjectId()).isEqualTo(1L);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getCommentsPaginated_appliesDescSort() {
        Page<Comment> page = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
        when(repository.findAllPaginated(any(Pageable.class))).thenReturn(page);

        service.getCommentsPaginated(0, 10, "id");

        verify(repository).findAllPaginated(argThat(pageable ->
                pageable.getSort().getOrderFor("id") != null &&
                        pageable.getSort().getOrderFor("id").getDirection() == Sort.Direction.DESC
        ));
    }

    @Test
    void getCommentsPaginated_respectsPageAndSizeParams() {
        Page<Comment> page = new PageImpl<>(List.of(), PageRequest.of(2, 5), 0);
        when(repository.findAllPaginated(any(Pageable.class))).thenReturn(page);

        service.getCommentsPaginated(2, 5, "id");

        verify(repository).findAllPaginated(argThat(pageable ->
                pageable.getPageNumber() == 2 && pageable.getPageSize() == 5
        ));
    }

    @Test
    void getCommentsByProjectPaginated_filtersCorrectly() {
        Page<Comment> page = new PageImpl<>(List.of(comment), PageRequest.of(0, 10), 1);
        when(repository.findByProjectIdPaginated(eq(1L), any(Pageable.class))).thenReturn(page);

        Page<CommentResponseDto> result = service.getCommentsByProjectPaginated(1L, 0, 10, "id");

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getProjectId()).isEqualTo(1L);
        verify(repository).findByProjectIdPaginated(eq(1L), any(Pageable.class));
    }

    @Test
    void getCommentsByProjectPaginated_returnsEmptyPageWhenNoComments() {
        Page<Comment> emptyPage = new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
        when(repository.findByProjectIdPaginated(eq(99L), any(Pageable.class))).thenReturn(emptyPage);

        Page<CommentResponseDto> result = service.getCommentsByProjectPaginated(99L, 0, 10, "id");

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    // ── NON-TRIVIAL 2: PATCH — JSON Merge Patch ───────────────────────────────

    @Test
    void patchComment_updatesOnlyContentWhenOnlyContentPresent() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));
        when(repository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentResponseDto result = service.patchComment(1L, Map.of("content", "Updated text"));

        assertThat(result.getContent()).isEqualTo("Updated text");
        assertThat(result.getProjectId()).isEqualTo(1L);    // unchanged
    }

    @Test
    void patchComment_updatesOnlyAuthorWhenOnlyAuthorPresent() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));
        when(repository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentResponseDto result = service.patchComment(1L, Map.of("author", "bob"));

        assertThat(result.getContent()).isEqualTo("Test comment");  // unchanged
    }

    @Test
    void patchComment_updatesProjectId() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));
        when(repository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentResponseDto result = service.patchComment(1L, Map.of("projectId", 20));

        assertThat(result.getProjectId()).isEqualTo(20L);
        assertThat(result.getContent()).isEqualTo("Test comment");  // unchanged
    }

    @Test
    void patchComment_appliesMultipleFieldsSimultaneously() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));
        when(repository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        CommentResponseDto result = service.patchComment(1L,
                Map.of("content", "New content", "author", "charlie"));

        assertThat(result.getContent()).isEqualTo("New content");
    }

    @Test
    void patchComment_throwsWhenContentIsBlank() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));

        assertThatThrownBy(() -> service.patchComment(1L, Map.of("content", "  ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("content");
    }

    @Test
    void patchComment_throwsWhenCommentNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.patchComment(99L, Map.of("content", "x")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }

    // ── NON-TRIVIAL 3: Batch insert ───────────────────────────────────────────

    @Test
    void addCommentsBatch_savesAllCommentsAndReturnsDtos() {
        Comment second = new Comment();
        second.setCommentId(2L);
        second.setContent("Second comment");
        second.setProjectId(10L);

        when(repository.save(comment)).thenReturn(comment);
        when(repository.save(second)).thenReturn(second);

        List<CommentResponseDto> result = service.addCommentsBatch(List.of(comment, second));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getContent()).isEqualTo("Test comment");
        assertThat(result.get(1).getContent()).isEqualTo("Second comment");
        verify(repository, times(2)).save(any(Comment.class));
    }

    @Test
    void addCommentsBatch_throwsWhenAnyCommentHasBlankContent() {
        Comment invalid = new Comment();
        invalid.setContent("   ");
        invalid.setProjectId(10L);

        // First comment saves fine; second throws — entire batch should roll back
        when(repository.save(comment)).thenReturn(comment);

        assertThatThrownBy(() -> service.addCommentsBatch(List.of(comment, invalid)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("non-blank content");
    }

    @Test
    void addCommentsBatch_throwsOnEmptyList() {
        assertThatThrownBy(() -> service.addCommentsBatch(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── NON-TRIVIAL 4: Entity graph — enriched with UserCache ─────────────────

    @Test
    void getCommentWithUserInfo_returnsEnrichedDto() {
        comment.setUserCache(userCache);   // see helper note below
        when(repository.findByIdWithUserCache(1L)).thenReturn(Optional.of(comment));

        CommentResponseDto result = service.getCommentWithUserInfo(1L);

        assertThat(result.getEmail()).isEqualTo("alice@example.com");
        assertThat(result.getUserFullName()).isEqualTo("Alice Smith");
        verify(repository).findByIdWithUserCache(1L);
    }

    @Test
    void getCommentWithUserInfo_throwsWhenNotFound() {
        when(repository.findByIdWithUserCache(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCommentWithUserInfo(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getCommentsByProjectWithUserInfo_returnsList() {
        comment.setUserCache(userCache);
        when(repository.findByProjectIdWithUserCache(10L)).thenReturn(List.of(comment));

        List<CommentResponseDto> result = service.getCommentsByProjectWithUserInfo(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getEmail()).isEqualTo("alice@example.com");
        verify(repository).findByProjectIdWithUserCache(10L);
    }

    // ── NON-TRIVIAL 5: Custom JPQL search ────────────────────────────────────

    @Test
    void searchComments_filtersByKeyword() {
        when(repository.searchComments("great")).thenReturn(List.of(comment));

        List<CommentResponseDto> result = service.searchComments("great");

        assertThat(result).hasSize(1);
        verify(repository).searchComments("great");
    }

    @Test
    void searchComments_passesNullsWhenParamAbsent() {
        when(repository.searchComments(null)).thenReturn(List.of(comment));

        List<CommentResponseDto> result = service.searchComments(null);

        assertThat(result).hasSize(1);
        verify(repository).searchComments(null);
    }

    @Test
    void searchComments_returnsEmptyWhenNoMatch() {
        when(repository.searchComments("xyz")).thenReturn(List.of());

        assertThat(service.searchComments("xyz")).isEmpty();
    }

    @Test
    void getCommentCountsPerProject_returnsCorrectMap() {
        when(repository.countPerProject()).thenReturn(
                List.of(new Object[]{10L, 3L}, new Object[]{20L, 7L})
        );

        Map<Long, Long> result = service.getCommentCountsPerProject();

        assertThat(result).containsEntry(10L, 3L).containsEntry(20L, 7L);
    }

    @Test
    void getCommentCountsPerProject_returnsEmptyMapWhenNoComments() {
        when(repository.countPerProject()).thenReturn(List.of());

        assertThat(service.getCommentCountsPerProject()).isEmpty();
    }
}