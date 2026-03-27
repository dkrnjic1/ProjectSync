package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CommentRepository extends JpaRepository<Comment, Long> {
}