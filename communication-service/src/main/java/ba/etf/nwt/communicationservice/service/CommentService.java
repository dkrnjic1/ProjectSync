package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.entity.Comment;
import ba.etf.nwt.communicationservice.repository.CommentRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CommentService {

    private final CommentRepository repository;

    public CommentService(CommentRepository repository) {
        this.repository = repository;
    }

    public Comment addComment(Comment comment) {
        return repository.save(comment);
    }

    public List<Comment> getAllComments() {
        return repository.findAll();
    }

    public Comment getCommentById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Comment not found with id: " + id));
    }

    public List<Comment> getCommentsByUser(Long userId) {
        return repository.findByUserId(userId);
    }

    public List<Comment> getCommentsByProjectId(Long targetId) {
        return repository.findByProjectId(targetId);
    }

    public Comment updateComment(Long id, Comment updated) {
        Comment existing = getCommentById(id);
        existing.setContent(updated.getContent());
        return repository.save(existing);
    }

    public void deleteComment(Long id) {
        if (!repository.existsById(id)) {
            throw new RuntimeException("Comment not found with id: " + id);
        }
        repository.deleteById(id);
    }

    public Page<Comment> getCommentsPaginated(Pageable pageable) {
        return repository.findAll(pageable);
    }
}
