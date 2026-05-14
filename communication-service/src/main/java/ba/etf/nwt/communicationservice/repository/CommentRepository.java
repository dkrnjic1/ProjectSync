package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.Comment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    // ── Pagination ────────────────────────────────────────────────────────────
    @Query("SELECT c FROM Comment c ORDER BY c.commentId DESC")
    Page<Comment> findAllPaginated(Pageable pageable);

    @Query("SELECT c FROM Comment c WHERE c.projectId = :projectId")
    Page<Comment> findByProjectIdPaginated(@Param("projectId") Long projectId, Pageable pageable);

    // ── Entity graph — avoids N+1 when loading author's cached user data ──────
    // The named graph is declared on the Comment entity (see Comment.java).
    // JPA fetches Comment + UserCache join in a single SQL query.
    @EntityGraph(attributePaths = {"userCache"})
    @Query("SELECT c FROM Comment c WHERE c.commentId = :id")
    Optional<Comment> findByIdWithUserCache(@Param("id") Long id);

    @EntityGraph(attributePaths = {"userCache"})
    @Query("SELECT c FROM Comment c WHERE c.projectId = :projectId")
    List<Comment> findByProjectIdWithUserCache(@Param("projectId") Long projectId);

    // ── Custom JPQL — keyword search across content ─────────────────
    // This query cannot be expressed as a derived method name because it uses OR
    // across two fields and a LIKE on both simultaneously.
    @Query("""
            SELECT c FROM Comment c
            WHERE (:keyword IS NULL OR LOWER(c.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    List<Comment> searchComments(@Param("keyword") String keyword);

    // Custom JPQL — count comments per project, not auto-derivable with grouping
    @Query("SELECT c.projectId, COUNT(c) FROM Comment c GROUP BY c.projectId")
    List<Object[]> countPerProject();

    List<Comment> findByProjectId(Long projectId);
    /**
     * Keyword search scoped to a set of projectIds.
     * Used by GET /search for LEAD (own projects) and DEVELOPER (assigned projects).
     * The projectIds list is resolved by the service via Feign before this query runs.
     */
    @Query("""
            SELECT c FROM Comment c
            WHERE c.projectId IN :projectIds
              AND (:keyword IS NULL
                   OR LOWER(c.content) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    List<Comment> searchCommentsByProjectIds(
            @Param("projectIds") List<Long> projectIds,
            @Param("keyword") String keyword);
}