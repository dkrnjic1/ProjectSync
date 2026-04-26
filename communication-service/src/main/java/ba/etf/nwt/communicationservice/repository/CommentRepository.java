package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    List<Comment> findByUserId(Long userId);
    List<Comment> findByProjectId(Long projectId);
}