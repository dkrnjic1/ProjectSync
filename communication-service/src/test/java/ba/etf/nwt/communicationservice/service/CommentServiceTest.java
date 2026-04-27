package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.repository.CommentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository repository;

    @InjectMocks
    private CommentService service;

    private Comment comment;

    @BeforeEach
    void setUp() {
        comment = new Comment();
        comment.setUserId(1L);
        comment.setContent("Test comment");
        comment.setProjectId(1L);
    }

    // ── addComment ───────────────────────────────────────────────────────────

    @Test
    void addComment_savesAndReturnsComment() {
        when(repository.save(comment)).thenReturn(comment);

        Comment result = service.addComment(comment);

        assertThat(result).isEqualTo(comment);
        verify(repository).save(comment);
    }

    // ── getAllComments ────────────────────────────────────────────────────────

    @Test
    void getAllComments_returnsAllComments() {
        when(repository.findAll()).thenReturn(List.of(comment));

        List<Comment> result = service.getAllComments();

        assertThat(result).hasSize(1).contains(comment);
    }

    @Test
    void getAllComments_returnsEmptyListWhenNone() {
        when(repository.findAll()).thenReturn(List.of());

        List<Comment> result = service.getAllComments();

        assertThat(result).isEmpty();
    }

    // ── getCommentById ────────────────────────────────────────────────────────

    @Test
    void getCommentById_returnsCommentWhenFound() {
        when(repository.findById(1L)).thenReturn(Optional.of(comment));

        Comment result = service.getCommentById(1L);

        assertThat(result).isEqualTo(comment);
    }

    @Test
    void getCommentById_throwsWhenNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCommentById(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }

    // ── getCommentsByAuthor ───────────────────────────────────────────────────

    @Test
    void getCommentsByUser_returnsMatchingComments() {
        when(repository.findByUserId(1L)).thenReturn(List.of(comment));

        List<Comment> result = service.getCommentsByUser(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo(1L);
    }

    @Test
    void getCommentsByUser_returnsEmptyWhenNone() {
        when(repository.findByUserId(99L)).thenReturn(List.of());

        assertThat(service.getCommentsByUser(99L)).isEmpty();
    }

    // ── getCommentsByTargetId ─────────────────────────────────────────────────

    @Test
    void getCommentsByProjectId_returnsMatchingComments() {
        when(repository.findByProjectId(1L)).thenReturn(List.of(comment));

        List<Comment> result = service.getCommentsByProjectId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(1L);
    }

    // ── updateComment ─────────────────────────────────────────────────────────

    @Test
    void updateComment_updatesContentAndSaves() {
        Comment updated = new Comment();
        updated.setContent("Updated content");

        when(repository.findById(4L)).thenReturn(Optional.of(comment));
        when(repository.save(any(Comment.class))).thenAnswer(inv -> inv.getArgument(0));

        Comment result = service.updateComment(4L, updated);

        assertThat(result.getContent()).isEqualTo("Updated content");
        verify(repository).save(comment);
    }

    @Test
    void updateComment_throwsWhenCommentNotFound() {
        when(repository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateComment(99L, new Comment()))
                .isInstanceOf(RuntimeException.class);
    }

    // ── deleteComment ─────────────────────────────────────────────────────────

    @Test
    void deleteComment_deletesSuccessfully() {
        when(repository.existsById(4L)).thenReturn(true);

        service.deleteComment(4L);

        verify(repository).deleteById(4L);
    }

    @Test
    void deleteComment_throwsWhenNotFound() {
        when(repository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteComment(99L))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("99");
    }

    // ── getCommentsPaginated ──────────────────────────────────────────────────

    /*@Test
    void getCommentsPaginated_returnsPageOfComments() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Comment> page = new PageImpl<>(List.of(comment));
        when(repository.findAll(pageable)).thenReturn(page);

        Page<Comment> result = service.getCommentsPaginated(pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0)).isEqualTo(comment);
    }*/
}