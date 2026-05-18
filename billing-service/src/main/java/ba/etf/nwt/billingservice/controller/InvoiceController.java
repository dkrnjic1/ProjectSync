package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.InvoiceCreateDto;
import ba.etf.nwt.billingservice.dto.InvoiceResponseDto;
import ba.etf.nwt.billingservice.dto.InvoiceStatusUpdateDto;
import ba.etf.nwt.billingservice.dto.InvoiceUpdateDto;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import ba.etf.nwt.billingservice.service.InvoiceAuthorizationService;
import ba.etf.nwt.billingservice.service.InvoiceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import ba.etf.nwt.billingservice.dto.*;
import ba.etf.nwt.billingservice.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/invoices")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService             invoiceService;
    private final InvoiceAuthorizationService authz;

    // ─── Read endpoints ───────────────────────────────────────────────────────

    /**
     * GET /api/invoices
     * All roles can see invoices but scoped to their projects.
     */
    @GetMapping
    public List<InvoiceResponseDto> getAllInvoices() {
        if (SecurityUtils.isAdmin()) {
            return invoiceService.getAllInvoices();
        }
        if (SecurityUtils.isLead()) {
            return invoiceService.getInvoicesByProjectOwner(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return invoiceService.getInvoicesByDeveloper(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isClient()) {
            return invoiceService.getInvoicesByClient(SecurityUtils.currentUserId());
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/invoices/{id}
     */
    @GetMapping("/{id}")
    public InvoiceResponseDto getInvoiceById(@PathVariable Long id) {
        authz.assertCanReadInvoice(id);
        return invoiceService.getInvoiceById(id);
    }

    /**
     * GET /api/invoices/project/{projectId}
     */
    @GetMapping("/project/{projectId}")
    public List<InvoiceResponseDto> getInvoicesByProject(@PathVariable Long projectId) {
        authz.assertCanReadInvoicesByProject(projectId);
        return invoiceService.getInvoicesByProjectId(projectId);
    }

    // ─── Create ───────────────────────────────────────────────────────────────

    /**
     * POST /api/invoices
     * ADMIN or the LEAD who owns the project.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponseDto createInvoice(@Valid @RequestBody InvoiceCreateDto dto) {
        authz.assertCanCreateInvoice(dto.getProjectId());
        return invoiceService.createInvoice(dto);
    }

    /**
     * POST /api/invoices/batch
     * Same ownership rule — all invoices in the batch must belong to a project the LEAD owns.
     */
    @PostMapping("/batch")
    public ResponseEntity<List<InvoiceResponseDto>> createBatch(
            @Valid @RequestBody List<InvoiceCreateDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        // Validate ownership for each distinct projectId in the batch
        dtos.stream()
                .map(InvoiceCreateDto::getProjectId)
                .distinct()
                .forEach(authz::assertCanCreateInvoice);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invoiceService.createInvoicesBatch(dtos));
    }

    // ─── Update ───────────────────────────────────────────────────────────────

    /**
     * PUT /api/invoices/{id}
     * ADMIN or the LEAD who owns the project this invoice belongs to.
     */
    @PutMapping("/{id}")
    public InvoiceResponseDto updateInvoice(
            @PathVariable Long id,
            @Valid @RequestBody InvoiceUpdateDto dto) {
        authz.assertCanMutateInvoice(id);
        return invoiceService.updateInvoice(id, dto);
    }

    /**
     * PATCH /api/invoices/{id}  (JSON Merge Patch)
     * Same ownership rule as PUT.
     */
    @PatchMapping(value = "/{id}", consumes = "application/merge-patch+json")
    public ResponseEntity<InvoiceResponseDto> patchInvoice(
            @PathVariable Long id,
            @RequestBody Map<String, Object> patch) {
        authz.assertCanMutateInvoice(id);
        return ResponseEntity.ok(invoiceService.patchInvoice(id, patch));
    }

    /**
     * PATCH /api/invoices/{id}/status
     * CLIENT of the project only (or ADMIN).
     * The client pays or cancels the invoice raised against their project.
     */
    @PatchMapping("/{id}/status")
    public InvoiceResponseDto updateInvoiceStatus(
            @PathVariable Long id,
            @Valid @RequestBody InvoiceStatusUpdateDto dto) {
        authz.assertCanUpdateInvoiceStatus(id);
        return invoiceService.updateInvoiceStatus(id, dto);
    }

    // ─── Delete ───────────────────────────────────────────────────────────────

    /**
     * DELETE /api/invoices/{id}
     * ADMIN or the LEAD who owns the project.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInvoice(@PathVariable Long id) {
        authz.assertCanMutateInvoice(id);
        invoiceService.deleteInvoice(id);
    }

    /**
     * DELETE /api/invoices/{id}/with-entries
     * Same ownership rule as DELETE /{id}.
     */
    @DeleteMapping("/{id}/with-entries")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWithTimeEntries(@PathVariable Long id) {
        authz.assertCanMutateInvoice(id);
        invoiceService.deleteInvoiceWithTimeEntries(id);
    }

    // ─── Bulk status ──────────────────────────────────────────────────────────

    /**
     * POST /api/invoices/project/{projectId}/bulk-status
     * ADMIN only.
     */
    @PostMapping("/project/{projectId}/bulk-status")
    public ResponseEntity<Map<String, Integer>> bulkUpdateStatus(
            @PathVariable Long projectId,
            @RequestBody Map<String, InvoiceStatus> body) {

        authz.assertCanBulkUpdateStatus();

        int updated = invoiceService.bulkUpdateProjectInvoiceStatus(
                projectId,
                body.get("fromStatus"),
                body.get("toStatus")
        );

        return ResponseEntity.ok(Map.of("updated", updated));
    }

    // ─── Pagination ───────────────────────────────────────────────────────────

    /**
     * GET /api/invoices/paginated
     * Scoped by role — same visibility rules as GET /.
     */
    @GetMapping("/paginated")
    public ResponseEntity<Page<InvoiceResponseDto>> getInvoicesPaginated(
            @RequestParam(defaultValue = "0")         int page,
            @RequestParam(defaultValue = "10")        int size,
            @RequestParam(defaultValue = "issueDate") String sortBy,
            @RequestParam(defaultValue = "DESC")      Sort.Direction direction) {
        if (SecurityUtils.isAdmin()) {
            return ResponseEntity.ok(invoiceService.getInvoicesPaginated(page, size, sortBy, direction));
        }
        if (SecurityUtils.isLead()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByProjectOwnerPaginated(
                    SecurityUtils.currentUserId(), page, size, sortBy, direction));
        }
        if (SecurityUtils.isDeveloper()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByDeveloperPaginated(
                    SecurityUtils.currentUserId(), page, size, sortBy, direction));
        }
        if (SecurityUtils.isClient()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByClientPaginated(
                    SecurityUtils.currentUserId(), page, size, sortBy, direction));
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    /**
     * GET /api/invoices/project/{projectId}/paginated
     */
    @GetMapping("/project/{projectId}/paginated")
    public ResponseEntity<Page<InvoiceResponseDto>> getByProjectPaginated(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "0")         int page,
            @RequestParam(defaultValue = "10")        int size,
            @RequestParam(defaultValue = "issueDate") String sortBy,
            @RequestParam(defaultValue = "DESC")      Sort.Direction direction) {
        authz.assertCanReadInvoicesByProject(projectId);
        return ResponseEntity.ok(
                invoiceService.getInvoicesByProjectPaginated(projectId, page, size, sortBy, direction));
    }

    /**
     * GET /api/invoices/status/{status}/paginated
     * Scoped by role.
     */
    @GetMapping("/status/{status}/paginated")
    public ResponseEntity<Page<InvoiceResponseDto>> getByStatusPaginated(
            @PathVariable InvoiceStatus status,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size) {
        if (SecurityUtils.isAdmin()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByStatusPaginated(status, page, size));
        }
        if (SecurityUtils.isLead()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByStatusAndOwnerPaginated(
                    SecurityUtils.currentUserId(), status, page, size));
        }
        if (SecurityUtils.isDeveloper()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByStatusAndDeveloperPaginated(
                    SecurityUtils.currentUserId(), status, page, size));
        }
        if (SecurityUtils.isClient()) {
            return ResponseEntity.ok(invoiceService.getInvoicesByStatusAndClientPaginated(
                    SecurityUtils.currentUserId(), status, page, size));
        }
        throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.FORBIDDEN);
    }

    // ─── Entity graph ─────────────────────────────────────────────────────────

    @GetMapping("/{id}/with-entries")
    public ResponseEntity<InvoiceResponseDto> getWithTimeEntries(@PathVariable Long id) {
        authz.assertCanReadInvoice(id);
        return ResponseEntity.ok(invoiceService.getInvoiceWithTimeEntries(id));
    }

    @GetMapping("/project/{projectId}/with-entries")
    public ResponseEntity<List<InvoiceResponseDto>> getByProjectWithTimeEntries(
            @PathVariable Long projectId) {
        authz.assertCanReadInvoicesByProject(projectId);
        return ResponseEntity.ok(invoiceService.getInvoicesByProjectWithTimeEntries(projectId));
    }

    // ─── Unprotected analytics (currently open per requirements) ─────────────

    /** GET /api/invoices/status/{status} */
    @GetMapping("/status/{status}")
    public ResponseEntity<List<InvoiceResponseDto>> getByStatus(@PathVariable InvoiceStatus status) {
        return ResponseEntity.ok(invoiceService.getInvoicesByStatus(status));
    }

    /** GET /api/invoices/above-amount?minAmount=1000 */
    @GetMapping("/above-amount")
    public ResponseEntity<List<InvoiceResponseDto>> getAboveAmount(
            @RequestParam Double minAmount) {
        return ResponseEntity.ok(invoiceService.getInvoicesAboveAmount(minAmount));
    }

    /** GET /api/invoices/revenue-summary */
    @GetMapping("/revenue-summary")
    public ResponseEntity<Map<Long, Map<String, Object>>> getRevenueSummary() {
        return ResponseEntity.ok(invoiceService.getRevenueSummaryPerProject());
    }
}