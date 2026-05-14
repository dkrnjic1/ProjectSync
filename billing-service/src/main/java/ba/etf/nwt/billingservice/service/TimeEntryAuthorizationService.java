package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.client.ProjectServiceClient;
import ba.etf.nwt.billingservice.client.dto.ProjectDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import ba.etf.nwt.billingservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Centralises all security/ownership decisions for the TimeEntry resource.
 *
 * Domain model:
 *   TimeEntry.userId     — the DEVELOPER who logged the work
 *   TimeEntry.projectId  — which project the work was done on
 *   TimeEntry → Invoice  — which invoice aggregates this entry
 *
 * Ownership chains:
 *   DEVELOPER  → TimeEntry.userId == currentUserId()
 *   LEAD       → TimeEntry.projectId → Project.ownerUserId == currentUserId()
 *   CLIENT     → TimeEntry.projectId → Project.clientId   == currentUserId()
 *
 * Project info is fetched via Feign (project-service over Eureka).
 * FeignSecurityConfig ensures the current user's headers are forwarded.
 *
 * Visibility rules:
 *   ADMIN     → all time entries
 *   LEAD      → time entries for projects they own
 *   DEVELOPER → only their own time entries (userId == currentUserId)
 *   CLIENT    → time entries on invoices for their project
 *
 * Write rules (create / update / delete):
 *   ADMIN     → all
 *   DEVELOPER → only entries where userId == currentUserId()
 *   LEAD      → forbidden (leads manage invoices, not time logs)
 *   CLIENT    → forbidden
 */
@Service
@RequiredArgsConstructor
public class TimeEntryAuthorizationService {

    private final TimeEntryRepository  timeEntryRepository;
    private final InvoiceRepository    invoiceRepository;
    private final ProjectServiceClient projectClient;

    // ─── Read checks ──────────────────────────────────────────────────────────

    /**
     * GET /{id} — single time entry visibility.
     */
    public void assertCanReadTimeEntry(Long timeEntryId) {
        if (SecurityUtils.isAdmin()) return;

        TimeEntry entry = loadTimeEntry(timeEntryId);

        if (SecurityUtils.isDeveloper()) {
            // Developers only see their own entries
            if (!SecurityUtils.isCurrentUser(entry.getUserId())) throw forbidden();
            return;
        }
        if (SecurityUtils.isLead()) {
            // Lead sees entries on their projects
            assertIsProjectOwner(fetchProject(entry.getProjectId()));
            return;
        }
        if (SecurityUtils.isClient()) {
            // Client sees entries on their project
            assertIsProjectClient(fetchProject(entry.getProjectId()));
            return;
        }
        throw forbidden();
    }

    /**
     * GET /project/{projectId} — all time entries for a project.
     * ADMIN, owning LEAD, or CLIENT of the project.
     * DEVELOPER is excluded from the project-wide list — they use GET /user/{userId}.
     */
    public void assertCanReadByProject(Long projectId) {
        if (SecurityUtils.isAdmin()) return;

        ProjectDto project = fetchProject(projectId);

        if (SecurityUtils.isLead()) {
            assertIsProjectOwner(project);
            return;
        }
        if (SecurityUtils.isClient()) {
            assertIsProjectClient(project);
            return;
        }
        // Developer does not get a project-wide view — too broad.
        // They access their own entries via GET /user/{userId}.
        throw forbidden();
    }

    /**
     * GET /invoice/{invoiceId} — all time entries for an invoice.
     * ADMIN, owning LEAD, or CLIENT of the invoice's project.
     * DEVELOPER: sees only their own entries on this invoice — handled in controller.
     */
    public void assertCanReadByInvoice(Long invoiceId) {
        if (SecurityUtils.isAdmin()) return;

        Invoice invoice = loadInvoice(invoiceId);
        ProjectDto project = fetchProject(invoice.getProjectId());

        if (SecurityUtils.isLead()) {
            assertIsProjectOwner(project);
            return;
        }
        if (SecurityUtils.isClient()) {
            assertIsProjectClient(project);
            return;
        }
        if (SecurityUtils.isDeveloper()) {
            // Developer may query entries by invoice but only sees their own —
            // the service filters by userId. We just verify they belong to the project.
            assertDeveloperBelongsToProject(invoice.getProjectId());
            return;
        }
        throw forbidden();
    }

    /**
     * GET /user/{userId} and GET /user/{userId}/paginated.
     * ADMIN or the developer themselves.
     * LEAD may also query by userId to see a developer's contribution on their projects —
     * but the service layer must further filter by project ownership.
     */
    public void assertCanReadByUser(Long userId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isDeveloper() && SecurityUtils.isCurrentUser(userId)) return;
        if (SecurityUtils.isLead()) return; // service filters to own-project entries only
        throw forbidden();
    }

    // ─── Write checks ─────────────────────────────────────────────────────────

    /**
     * POST / and POST /batch — create time entries.
     * ADMIN or DEVELOPER.
     * For DEVELOPER: the entry's userId must equal currentUserId.
     * This is validated in the controller before calling the service.
     */
    public void assertCanCreateTimeEntry(Long entryUserId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isDeveloper()) {
            // Developer can only log their own work
            if (!SecurityUtils.isCurrentUser(entryUserId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Developers may only create time entries for themselves");
            }
            return;
        }
        throw forbidden();
    }

    /**
     * PUT /{id} — full update.
     * ADMIN or the DEVELOPER who owns the entry.
     */
    public void assertCanUpdateTimeEntry(Long timeEntryId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isDeveloper()) {
            TimeEntry entry = loadTimeEntry(timeEntryId);
            if (!SecurityUtils.isCurrentUser(entry.getUserId())) throw forbidden();
            return;
        }
        throw forbidden();
    }

    /**
     * DELETE /{id}.
     * ADMIN or the DEVELOPER who owns the entry.
     */
    public void assertCanDeleteTimeEntry(Long timeEntryId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isDeveloper()) {
            TimeEntry entry = loadTimeEntry(timeEntryId);
            if (!SecurityUtils.isCurrentUser(entry.getUserId())) throw forbidden();
            return;
        }
        throw forbidden();
    }

    // ─── Aggregate/analytics checks ───────────────────────────────────────────

    /**
     * GET /invoice/{invoiceId}/hours-per-user — aggregate view.
     * ADMIN, owning LEAD, or CLIENT of the project.
     * Developers should not see aggregate breakdowns across all users.
     */
    public void assertCanReadHoursPerUser(Long invoiceId) {
        if (SecurityUtils.isAdmin()) return;

        Invoice invoice = loadInvoice(invoiceId);
        ProjectDto project = fetchProject(invoice.getProjectId());

        if (SecurityUtils.isLead()) {
            assertIsProjectOwner(project);
            return;
        }
        if (SecurityUtils.isClient()) {
            assertIsProjectClient(project);
            return;
        }
        throw forbidden();
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private void assertIsProjectOwner(ProjectDto project) {
        if (!SecurityUtils.isCurrentUser(project.getOwnerUserId())) throw forbidden();
    }

    private void assertIsProjectClient(ProjectDto project) {
        if (!SecurityUtils.isCurrentUser(project.getClientId())) throw forbidden();
    }

    /**
     * Verifies a DEVELOPER belongs to a project by checking via project-service Feign.
     * The Feign call forwards user headers — project-service applies its own
     * developer visibility check (existsByProjectIdAndAssignedUserId).
     * A 403 from project-service is re-thrown here as a local 403.
     */
    private void assertDeveloperBelongsToProject(Long projectId) {
        fetchProject(projectId); // throws 403 if developer has no task there
    }

    private TimeEntry loadTimeEntry(Long id) {
        return timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "TimeEntry not found: " + id));
    }

    private Invoice loadInvoice(Long id) {
        return invoiceRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Invoice not found: " + id));
    }

    private ProjectDto fetchProject(Long projectId) {
        try {
            return projectClient.getProjectById(projectId);
        } catch (feign.FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Project not found: " + projectId);
        } catch (feign.FeignException.Forbidden e) {
            throw forbidden();
        } catch (feign.FeignException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not reach project-service");
        }
    }

    private ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You do not have permission to perform this action");
    }
}
