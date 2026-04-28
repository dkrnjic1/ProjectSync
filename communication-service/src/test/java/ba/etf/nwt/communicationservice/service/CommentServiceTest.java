package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.dto.CommentResponseDto;
import ba.etf.nwt.communicationservice.entity.Comment;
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

@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

    @Mock
    private CommentRepository repository;

    @Mock
    private UserCacheService userCacheService;

    @InjectMocks
    private CommentService service;

    private Comment comment;

    @BeforeEach
    void setUp() {
        comment = new Comment();
        comment.setCommentId(1L);
        comment.setUserId(1L);
        comment.setProjectId(1L);
        comment.setContent("Test comment");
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
}