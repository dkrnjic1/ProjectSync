package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.client.ProjectServiceClient;
import ba.etf.nwt.billingservice.client.dto.ProjectDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Centralises all security/ownership decisions for the billing service.
 *
 * Ownership chain:
 *   Invoice → projectId → Project.ownerUserId  (LEAD check)
 *                       → Project.clientId     (CLIENT check)
 *
 * The project is fetched via Feign (Eureka: project-service).
 * Results are NOT cached here — the project-service already has a user cache
 * and the call is lightweight.
 *
 * Visibility rules (read access):
 *   ADMIN     → all invoices
 *   LEAD      → invoices for projects they own (ownerUserId == currentUserId)
 *   DEVELOPER → invoices for projects they are assigned to
 *               NOTE: developer-project membership is resolved via the project-service
 *               (a developer belongs to a project if they have an assigned task there).
 *               Since billing has no task data, we call project-service to verify.
 *   CLIENT    → invoices for their project (clientId == currentUserId)
 */
@Service
@RequiredArgsConstructor
public class InvoiceAuthorizationService {

    private final InvoiceRepository      invoiceRepository;
    private final ProjectServiceClient   projectClient;

    // ─── Read checks ──────────────────────────────────────────────────────────

    /**
     * Any authenticated role can read invoices — but only for projects they belong to.
     */
    public void assertCanReadInvoice(Long invoiceId) {
        if (SecurityUtils.isAdmin()) return;
        Invoice  invoice = loadInvoice(invoiceId);
        ProjectDto project = fetchProject(invoice.getProjectId());
        assertVisibility(project);
    }

    public void assertCanReadInvoicesByProject(Long projectId) {
        if (SecurityUtils.isAdmin()) return;
        ProjectDto project = fetchProject(projectId);
        assertVisibility(project);
    }

    // ─── Write checks ─────────────────────────────────────────────────────────

    /**
     * Create/PUT/PATCH/DELETE — ADMIN or the LEAD who owns the project.
     */
    public void assertCanMutateInvoice(Long invoiceId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isLead()) {
            Invoice    invoice = loadInvoice(invoiceId);
            ProjectDto project = fetchProject(invoice.getProjectId());
            assertIsProjectOwner(project);
            return;
        }
        throw forbidden();
    }

    /**
     * Create invoice — project ownership checked against the projectId in the dto.
     */
    public void assertCanCreateInvoice(Long projectId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isLead()) {
            ProjectDto project = fetchProject(projectId);
            assertIsProjectOwner(project);
            return;
        }
        throw forbidden();
    }

    /**
     * PATCH /{id}/status — CLIENT of the project or ADMIN.
     * The CLIENT approves/rejects the invoice raised against their project.
     */
    public void assertCanUpdateInvoiceStatus(Long invoiceId) {
        if (SecurityUtils.isAdmin()) return;
        if (SecurityUtils.isClient()) {
            Invoice    invoice = loadInvoice(invoiceId);
            ProjectDto project = fetchProject(invoice.getProjectId());
            if (!SecurityUtils.isCurrentUser(project.getClientId())) throw forbidden();
            return;
        }
        throw forbidden();
    }

    /**
     * POST /project/{projectId}/bulk-status — ADMIN only.
     */
    public void assertCanBulkUpdateStatus() {
        if (SecurityUtils.isAdmin()) return;
        throw forbidden();
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    /**
     * Shared visibility check used by all read endpoints.
     * DEVELOPER visibility: the project-service already guards GET /projects/{id}
     * with an assigned-task check. We replicate that call here by attempting a
     * GET /projects/{id} as the current user — if the gateway forwards the same
     * headers, the project-service will 403 if the developer has no task there.
     *
     * Simpler alternative adopted here: trust the project-service's response —
     * if we can fetch the project, the LEAD/DEVELOPER check at project-service level
     * already passed via gateway. For CLIENT and LEAD we do an explicit field check.
     */
    private void assertVisibility(ProjectDto project) {
        if (SecurityUtils.isLead()) {
            assertIsProjectOwner(project);
            return;
        }
        if (SecurityUtils.isClient()) {
            if (!SecurityUtils.isCurrentUser(project.getClientId())) throw forbidden();
            return;
        }
        if (SecurityUtils.isDeveloper()) {
            // The Feign call to project-service passes through the gateway headers,
            // so if the developer has no task on this project, the project-service
            // will already have returned 403/404, and fetchProject() will have thrown.
            // Nothing extra needed here.
            return;
        }
        throw forbidden();
    }

    private void assertIsProjectOwner(ProjectDto project) {
        if (!SecurityUtils.isCurrentUser(project.getOwnerUserId())) throw forbidden();
    }

    private Invoice loadInvoice(Long invoiceId) {
        return invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Invoice not found: " + invoiceId));
    }

    private ProjectDto fetchProject(Long projectId) {
        try {
            return projectClient.getProjectById(projectId);
        } catch (feign.FeignException.NotFound e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Project not found: " + projectId);
        } catch (feign.FeignException.Forbidden e) {
            // Project-service denied access — propagate as 403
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