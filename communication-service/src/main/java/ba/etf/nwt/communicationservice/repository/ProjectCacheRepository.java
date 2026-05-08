package ba.etf.nwt.communicationservice.repository;

import ba.etf.nwt.communicationservice.entity.ProjectCache;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectCacheRepository extends JpaRepository<ProjectCache, Long> {

    Optional<ProjectCache> findByProjectId(Long projectId);

    // Custom JPQL — stale entries older than a given threshold
    @Query("SELECT p FROM ProjectCache p WHERE p.cachedAt < :threshold")
    List<ProjectCache> findStaleEntries(@Param("threshold") LocalDateTime threshold);

    // Bulk delete stale entries before re-fetching
    @Modifying
    @Query("DELETE FROM ProjectCache p WHERE p.cachedAt < :threshold")
    int deleteStaleEntries(@Param("threshold") LocalDateTime threshold);

    // Search by partial name — LIKE not derivable for case-insensitive variant
    @Query("SELECT p FROM ProjectCache p WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :term, '%'))")
    List<ProjectCache> findByNameLike(@Param("term") String term);
}