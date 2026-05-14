package ba.etf.nwt.billingservice.repository;

import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    // ── Pagination & sorting ──────────────────────────────────────────────────
    @Query("SELECT i FROM Invoice i ORDER BY i.issueDate DESC")
    Page<Invoice> findAllPaginated(Pageable pageable);

    @Query("SELECT i FROM Invoice i WHERE i.projectId = :projectId")
    Page<Invoice> findByProjectIdPaginated(@Param("projectId") Long projectId, Pageable pageable);

    // ── Entity graph — fetch Invoice with its TimeEntries in one JOIN ─────────
    // Prevents N+1 when the caller needs both the invoice and its line items.
    @EntityGraph(attributePaths = {"timeEntries"})
    @Query("SELECT i FROM Invoice i WHERE i.invoiceId = :id")
    Optional<Invoice> findByIdWithTimeEntries(@Param("id") Long id);

    @EntityGraph(attributePaths = {"timeEntries"})
    @Query("SELECT i FROM Invoice i WHERE i.projectId = :projectId")
    List<Invoice> findByProjectIdWithTimeEntries(@Param("projectId") Long projectId);

    // ── Custom JPQL — filter by status (not derivable with mixed case logic) ───
    @Query("SELECT i FROM Invoice i WHERE i.status = :status")
    List<Invoice> findByStatus(@Param("status") InvoiceStatus status);

    @Query("SELECT i FROM Invoice i WHERE i.status = :status")
    Page<Invoice> findByStatusPaginated(@Param("status") InvoiceStatus status, Pageable pageable);

    // ── Custom JPQL — invoices with amount above a threshold ──────────────────
    // Not expressible as a single derived method with the ordering requirement.
    @Query("SELECT i FROM Invoice i WHERE i.totalAmount >= :minAmount ORDER BY i.totalAmount DESC")
    List<Invoice> findByTotalAmountGreaterThanEqual(@Param("minAmount") Double minAmount);

    // ── Custom JPQL — invoices in a date range ────────────────────────────────
    @Query("SELECT i FROM Invoice i WHERE i.issueDate BETWEEN :from AND :to ORDER BY i.issueDate ASC")
    List<Invoice> findByIssueDateBetween(@Param("from") Date from, @Param("to") Date to);

    // ── Bulk status update — single UPDATE statement, not derivable ───────────
    @Modifying
    @Query("UPDATE Invoice i SET i.status = :newStatus WHERE i.projectId = :projectId AND i.status = :currentStatus")
    int bulkUpdateStatusForProject(@Param("projectId") Long projectId,
                                   @Param("currentStatus") InvoiceStatus currentStatus,
                                   @Param("newStatus") InvoiceStatus newStatus);

    // ── Aggregate — revenue summary per project ───────────────────────────────
    @Query("SELECT i.projectId, SUM(i.totalAmount), COUNT(i) FROM Invoice i GROUP BY i.projectId")
    List<Object[]> getRevenueSummaryPerProject();

    // LEAD — invoices for projects they own (requires a join to project-service)
// Since billing-service has no Project entity locally, resolve this in InvoiceService:
// 1. Call projectClient to get all projectIds owned by the LEAD
// 2. Then: List<Invoice> findByProjectIdIn(List<Long> projectIds)
    List<Invoice> findByProjectIdIn(List<Long> projectIds);
    Page<Invoice> findByProjectIdIn(List<Long> projectIds, Pageable pageable);

    // CLIENT — invoices for their project (same pattern: resolve clientId → projectIds via Feign)
// In practice a client has one project, so:
    List<Invoice> findByProjectId(Long projectId);

    // Status + scoped
    Page<Invoice> findByStatusAndProjectIdIn(InvoiceStatus status, List<Long> projectIds, Pageable pageable);

}