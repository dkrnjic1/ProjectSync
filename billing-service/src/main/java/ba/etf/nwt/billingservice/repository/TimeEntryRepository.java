package ba.etf.nwt.billingservice.repository;

import ba.etf.nwt.billingservice.entity.TimeEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;

public interface TimeEntryRepository extends JpaRepository<TimeEntry, Long> {

    List<TimeEntry> findByProjectId(Long projectId);

    List<TimeEntry>  findByInvoice_InvoiceId(Long invoiceId);

    // ── Pagination & sorting ──────────────────────────────────────────────────
    @Query("SELECT t FROM TimeEntry t WHERE t.invoice.invoiceId = :invoiceId ORDER BY t.workDate DESC")
    Page<TimeEntry> findByInvoiceIdPaginated(@Param("invoiceId") Long invoiceId, Pageable pageable);

    @Query("SELECT t FROM TimeEntry t WHERE t.userId = :userId ORDER BY t.workDate DESC")
    Page<TimeEntry> findByUserIdPaginated(@Param("userId") Long userId, Pageable pageable);

    // ── Custom JPQL — entries for a user across all projects ─────────────────
    @Query("SELECT t FROM TimeEntry t WHERE t.userId = :userId ORDER BY t.workDate DESC")
    List<TimeEntry> findByUserId(@Param("userId") Long userId);

    // ── Custom JPQL — entries in a work-date range ────────────────────────────
    @Query("SELECT t FROM TimeEntry t WHERE t.invoice.invoiceId = :invoiceId AND t.workDate BETWEEN :from AND :to ORDER BY t.workDate ASC")
    List<TimeEntry> findByInvoiceIdAndWorkDateBetween(@Param("invoiceId") Long invoiceId,
                                                      @Param("from") Date from,
                                                      @Param("to") Date to);

    // ── Custom JPQL — keyword search in description ───────────────────────────
    @Query("SELECT t FROM TimeEntry t WHERE t.invoice.invoiceId = :invoiceId AND LOWER(t.description) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<TimeEntry> searchByDescription(@Param("invoiceId") Long invoiceId,
                                        @Param("keyword") String keyword);

    // ── Aggregate — total hours per user on a given invoice ───────────────────
    @Query("SELECT t.userId, SUM(t.hours) FROM TimeEntry t WHERE t.invoice.invoiceId = :invoiceId GROUP BY t.userId")
    List<Object[]> getTotalHoursPerUserForInvoice(@Param("invoiceId") Long invoiceId);

    // ── Aggregate — total hours per invoice for a project ────────────────────
    @Query("SELECT t.invoice.invoiceId, SUM(t.hours) FROM TimeEntry t WHERE t.projectId = :projectId GROUP BY t.invoice.invoiceId")
    List<Object[]> getTotalHoursPerInvoiceForProject(@Param("projectId") Long projectId);

    // ── Bulk delete — remove all entries for a given invoice ─────────────────
    // Used by the transactional invoice-deletion service method.
    @Modifying
    @Query("DELETE FROM TimeEntry t WHERE t.invoice.invoiceId = :invoiceId")
    int deleteAllByInvoiceId(@Param("invoiceId") Long invoiceId);

    // ── LEAD scoped — entries on projects they own ───────────────────────

    /**
     * GET / for LEAD — all time entries across projects they own.
     * Joins via projectId to check ownership.
     * Note: Project is in a different service, so we rely on the projectId field
     * stored on TimeEntry and cross-check via a sub-select against the projects
     * whose ownerUserId matches. Since billing-service has no Project entity,
     * this query is driven by a list of projectIds fetched from project-service
     * via Feign and passed in — see TimeEntryService.getTimeEntriesByProjectOwner().
     */
    List<TimeEntry> findByProjectIdIn(List<Long> projectIds);

    // ── DEVELOPER scoped — only their own entries on a given invoice ─────

    /**
     * GET /invoice/{invoiceId} for DEVELOPER — their entries on one invoice only.
     */
    @Query("""
            SELECT t FROM TimeEntry t
            WHERE t.invoice.invoiceId = :invoiceId
              AND t.userId = :userId
            """)
    List<TimeEntry> findByInvoiceIdAndUserId(
            @Param("invoiceId") Long invoiceId,
            @Param("userId") Long userId);

    /**
     * GET /invoice/{invoiceId}/paginated for DEVELOPER.
     */
    @Query("""
            SELECT t FROM TimeEntry t
            WHERE t.invoice.invoiceId = :invoiceId
              AND t.userId = :userId
            """)
    Page<TimeEntry> findByInvoiceIdAndUserIdPaginated(
            @Param("invoiceId") Long invoiceId,
            @Param("userId") Long userId,
            Pageable pageable);

    // ─LEAD scoped — entries by a specific user on owned projects ────────

    /**
     * GET /user/{userId} for LEAD — entries by a developer but only on owned projects.
     * The projectIds list is resolved via Feign before this query runs.
     */
    List<TimeEntry> findByUserIdAndProjectIdIn(Long userId, List<Long> projectIds);

    /**
     * GET /user/{userId}/paginated for LEAD.
     */
    Page<TimeEntry> findByUserIdAndProjectIdIn(Long userId, List<Long> projectIds, Pageable pageable);

    // ──DEVELOPER scoped date-range filter ───────────────────────────────

    /**
     * GET /invoice/{invoiceId}/date-range for DEVELOPER — their entries in date range.
     */
    @Query("""
            SELECT t FROM TimeEntry t
            WHERE t.invoice.invoiceId = :invoiceId
              AND t.userId = :userId
              AND t.workDate BETWEEN :from AND :to
            """)
    List<TimeEntry> findByInvoiceIdAndUserIdAndWorkDateBetween(
            @Param("invoiceId") Long invoiceId,
            @Param("userId") Long userId,
            @Param("from") Date from,
            @Param("to") Date to);

    // ── DEVELOPER scoped description search ──────────────────────────────

    /**
     * GET /invoice/{invoiceId}/search for DEVELOPER — keyword search in their entries only.
     */
    @Query("""
            SELECT t FROM TimeEntry t
            WHERE t.invoice.invoiceId = :invoiceId
              AND t.userId = :userId
              AND LOWER(t.description) LIKE LOWER(CONCAT('%', :keyword, '%'))
            """)
    List<TimeEntry> searchByDescriptionAndUser(
            @Param("invoiceId") Long invoiceId,
            @Param("userId") Long userId,
            @Param("keyword") String keyword);
}