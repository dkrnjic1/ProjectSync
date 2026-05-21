package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.client.ProjectServiceClient;
import ba.etf.nwt.billingservice.client.dto.ProjectDto;
import ba.etf.nwt.billingservice.dto.*;
import ba.etf.nwt.billingservice.dto.event.InvoiceCreatedEvent;
import ba.etf.nwt.billingservice.dto.event.InvoiceStatusChangedEvent;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import ba.etf.nwt.billingservice.security.SecurityUtils;
import ba.etf.nwt.billingservice.service.messaging.BillingEventProducer;
import feign.FeignException;
import jakarta.transaction.Transactional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
@AllArgsConstructor
@Slf4j
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final TimeEntryRepository timeEntryRepository;
    private final ProjectServiceClient projectClient;
    private final BillingEventProducer billingEventProducer;

    public List<InvoiceResponseDto> getAllInvoices() {
        return invoiceRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public InvoiceResponseDto getInvoiceById(Long id) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + id + " not found"));

        return mapToResponse(invoice);
    }

    public List<InvoiceResponseDto> getInvoicesByProjectId(Long projectId) {
        return invoiceRepository.findByProjectId(projectId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public InvoiceResponseDto createInvoice(InvoiceCreateDto dto) {

        Invoice invoice = new Invoice();
        invoice.setProjectId(dto.getProjectId());
        invoice.setIssueDate(new Date());
        invoice.setHourlyRate(dto.getHourlyRate());
        invoice.setExtraCosts(dto.getExtraCosts());

        invoice.setTotalHours(0.0);
        invoice.setStatus(InvoiceStatus.SENT);
        invoice.setClientComment(null);

        invoice.setTotalAmount(calculateTotalAmount(invoice));

        Invoice saved = invoiceRepository.save(invoice);
        // Fetch project info for the event (projectClient already used in authz)
          try {
             ProjectDto project = projectClient.getProjectById(dto.getProjectId());
              billingEventProducer.publishInvoiceCreated(new InvoiceCreatedEvent(
                                        saved.getInvoiceId(),
                                        saved.getProjectId(),
                                        project.getName(),       // add getName() to ProjectDto if not present
                                        project.getOwnerUserId(),
                                        project.getClientId(),
                                          saved.getTotalAmount()   // adjust field name to match your Invoice entity
                                ));
          } catch (Exception e) {
              // Event publish failure must never roll back the invoice save.
              // Log and continue — the invoice is the source of truth.
              log.warn("Failed to publish InvoiceCreatedEvent for invoice {}: {}",
                                        saved.getInvoiceId(), e.getMessage());
          }
        return mapToResponse(saved);
    }

    public InvoiceResponseDto updateInvoice(Long id, InvoiceUpdateDto dto) {

        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + id + " not found"));

        if (dto.getHourlyRate() != null) {
            invoice.setHourlyRate(dto.getHourlyRate());
        }

        if (dto.getExtraCosts() != null) {
            invoice.setExtraCosts(dto.getExtraCosts());
        }

        invoice.setTotalAmount(calculateTotalAmount(invoice));

        Invoice updated = invoiceRepository.save(invoice);

        return mapToResponse(updated);
    }

    public InvoiceResponseDto updateInvoiceStatus(Long id, InvoiceStatusUpdateDto dto) {

        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + id + " not found"));

        InvoiceStatus status = dto.getStatus();

        invoice.setStatus(status);

        if (dto.getClientComment() != null) {
            invoice.setClientComment(dto.getClientComment());
        }
        Invoice updated = invoiceRepository.save(invoice);

        // Only publish when a CLIENT changes the status — LEADs do not trigger
        // this notification (they own the invoice; notifying themselves is noise).
        if (SecurityUtils.isClient()) {
            try {
                ProjectDto project = projectClient.getProjectById(updated.getProjectId());
                // Resolve client's full name from UserCache (billing-service user cache)
                /*String clientFullName = userCacheService.getUserFullNameSafe(
                                          SecurityUtils.currentUserId());*/
                String clientFullName = "Firma Alfa";
                billingEventProducer.publishInvoiceStatusChanged(new InvoiceStatusChangedEvent(
                                             updated.getInvoiceId(),
                                             updated.getProjectId(),
                        project.getName(),
                        project.getOwnerUserId(),
                        SecurityUtils.currentUserId(),
                        clientFullName,
                        updated.getStatus()
                                             ));
            } catch (Exception e) {
                log.warn("Failed to publish InvoiceStatusChangedEvent for invoice {}: {}",
                        updated.getInvoiceId(), e.getMessage());
            }
        }
        return mapToResponse(updated);
    }

    public void deleteInvoice(Long id) {

        if (!invoiceRepository.existsById(id)) {
            throw new ResourceNotFoundException("Invoice with id " + id + " not found");
        }

        invoiceRepository.deleteById(id);
    }

    public void recalculateInvoiceTotals(Long invoiceId) {

        Invoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + invoiceId + " not found"));

        List<TimeEntry> entries = timeEntryRepository.findByInvoice_InvoiceId(invoiceId);

        double totalHours = entries.stream()
                .mapToDouble(TimeEntry::getHours)
                .sum();

        invoice.setTotalHours(totalHours);
        invoice.setTotalAmount(calculateTotalAmount(invoice));

        invoiceRepository.save(invoice);
    }

    // Pagination & sorting ───────────────────────────────────
    // The controller exposes page/size/sortBy as query params; the service builds
    // the Pageable so the controller stays thin. Both global and per-project views
    // are provided.

    public Page<InvoiceResponseDto> getInvoicesPaginated(int page, int size, String sortBy,
                                                         Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return invoiceRepository.findAllPaginated(pageable).map(this::mapToResponse);
    }

    public Page<InvoiceResponseDto> getInvoicesByProjectPaginated(Long projectId,
                                                                  int page, int size,
                                                                  String sortBy,
                                                                  Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return invoiceRepository.findByProjectIdPaginated(projectId, pageable).map(this::mapToResponse);
    }

    public Page<InvoiceResponseDto> getInvoicesByStatusPaginated(InvoiceStatus status,
                                                                 int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "issueDate"));
        return invoiceRepository.findByStatusPaginated(status, pageable).map(this::mapToResponse);
    }

    // PATCH — JSON Merge Patch ───────────────────────────────
    // Only the keys present in the patch map are applied; absent keys are ignored.
    // This is RFC 7396 merge-patch semantics without requiring a dedicated DTO.

    public InvoiceResponseDto patchInvoice(Long id, Map<String, Object> patch) {
        Invoice invoice = invoiceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + id + " not found"));

        if (patch.containsKey("hourlyRate")) {
            Object raw = patch.get("hourlyRate");
            if (raw == null) throw new IllegalArgumentException("hourlyRate must not be null");
            invoice.setHourlyRate(((Number) raw).doubleValue());
        }
        if (patch.containsKey("extraCosts")) {
            Object raw = patch.get("extraCosts");
            invoice.setExtraCosts(((Number) raw).doubleValue());
        }
        if (patch.containsKey("clientComment")) {
            // clientComment is the only nullable field — explicit null is valid here
            invoice.setClientComment((String) patch.get("clientComment"));
        }

        invoice.setTotalAmount(calculateTotalAmount(invoice));
        return mapToResponse(invoiceRepository.save(invoice));
    }

    // Batch create — all-or-nothing transaction ─────────────
    // All invoices are persisted inside one @Transactional boundary. If any DTO
    // fails validation mid-loop the entire batch rolls back — nothing is saved.

    public List<InvoiceResponseDto> createInvoicesBatch(List<InvoiceCreateDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            throw new IllegalArgumentException("Batch must contain at least one invoice");
        }
        List<InvoiceResponseDto> results = new ArrayList<>();
        for (InvoiceCreateDto dto : dtos) {
            if (dto.getHourlyRate() == null || dto.getHourlyRate() < 0) {
                throw new IllegalArgumentException("All invoices must have a non-negative hourly rate");
            }
            if (dto.getProjectId() == null) {
                throw new IllegalArgumentException("All invoices must have a projectId");
            }
            Invoice invoice = new Invoice();
            invoice.setProjectId(dto.getProjectId());
            invoice.setIssueDate(new Date());
            invoice.setHourlyRate(dto.getHourlyRate());
            invoice.setExtraCosts(dto.getExtraCosts() != null ? dto.getExtraCosts() : 0.0);
            invoice.setTotalHours(0.0);
            invoice.setStatus(InvoiceStatus.SENT);
            invoice.setClientComment(null);
            invoice.setTotalAmount(calculateTotalAmount(invoice));
            results.add(mapToResponse(invoiceRepository.save(invoice)));
        }
        return results;
    }

    // Entity graph — invoice with time entries in one query ───
    // Uses the @EntityGraph declared on InvoiceRepository so JPA fetches
    // Invoice + TimeEntry collection in a single JOIN, avoiding N+1 when the
    // caller needs to display the full invoice with its line items.

    public InvoiceResponseDto getInvoiceWithTimeEntries(Long id) {
        Invoice invoice = invoiceRepository.findByIdWithTimeEntries(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + id + " not found"));
        return mapToResponse(invoice);
    }

    public List<InvoiceResponseDto> getInvoicesByProjectWithTimeEntries(Long projectId) {
        try {
            projectClient.getProjectById(projectId);
        } catch (FeignException.NotFound e) {
            throw new ResourceNotFoundException(
                    "Project with id " + projectId + " not found"
            );
        }
        return invoiceRepository.findByProjectIdWithTimeEntries(projectId)
                .stream().map(this::mapToResponse).toList();
    }

    // Transactional multi-repo operation ─────────────────────
    // "Delete an invoice and all its time entries atomically."
    // Two repositories are touched inside one @Transactional boundary —
    // if either step fails, the whole operation rolls back.

    public void deleteInvoiceWithTimeEntries(Long id) {
        if (!invoiceRepository.existsById(id)) {
            throw new ResourceNotFoundException("Invoice with id " + id + " not found");
        }
        // Step 1: bulk-delete all child time entries (single DELETE statement)
        timeEntryRepository.deleteAllByInvoiceId(id);
        // Step 2: delete the parent invoice
        invoiceRepository.deleteById(id);
    }

    // Transactional bulk status update across a project ──────
    // Changes the status of every invoice in a project from one value to another
    // atomically. Uses the @Modifying bulk UPDATE query — no individual saves.
    // Returns the count of affected rows so the caller can confirm the operation.

    public int bulkUpdateProjectInvoiceStatus(Long projectId,
                                              InvoiceStatus fromStatus, InvoiceStatus toStatus) {
        return invoiceRepository.bulkUpdateStatusForProject(projectId, fromStatus, toStatus);
    }

    // Custom JPQL filters ───────────────────────────────────

    public List<InvoiceResponseDto> getInvoicesByStatus(InvoiceStatus status) {
        return invoiceRepository.findByStatus(status)
                .stream().map(this::mapToResponse).toList();
    }

    /*public List<InvoiceResponseDto> getInvoicesByDateRange(Date from, Date to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both from and to dates are required");
        }
        if (from.after(to)) {
            throw new IllegalArgumentException("from date must not be after to date");
        }
        return invoiceRepository.findByIssueDateBetween(from, to)
                .stream().map(this::mapToResponse).toList();
    }*/

    public List<InvoiceResponseDto> getInvoicesAboveAmount(Double minAmount) {
        if (minAmount == null || minAmount < 0) {
            throw new IllegalArgumentException("minAmount must be non-negative");
        }
        return invoiceRepository.findByTotalAmountGreaterThanEqual(minAmount)
                .stream().map(this::mapToResponse).toList();
    }

    // Revenue summary per project ────────────────────────────
    // Uses a GROUP BY aggregate custom JPQL — not expressible as a derived method.
    // Returns a map of projectId → {totalRevenue, invoiceCount}.

    public Map<Long, Map<String, Object>> getRevenueSummaryPerProject() {
        Map<Long, Map<String, Object>> result = new LinkedHashMap<>();
        for (Object[] row : invoiceRepository.getRevenueSummaryPerProject()) {
            Long projectId   = (Long) row[0];
            Double revenue   = (Double) row[1];
            Long count       = (Long) row[2];
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("totalRevenue", revenue);
            summary.put("invoiceCount", count);
            result.put(projectId, summary);
        }
        return result;
    }

    // ── LEAD: invoices for all projects this lead owns ────────────────────────

    public List<InvoiceResponseDto> getInvoicesByProjectOwner(Long ownerUserId) {
        List<Long> projectIds = projectClient.getProjectIdsByOwner(ownerUserId);
        return invoiceRepository.findByProjectIdIn(projectIds).stream().map(this::mapToResponse).toList();
    }

    public Page<InvoiceResponseDto> getInvoicesByProjectOwnerPaginated(
            Long ownerUserId, int page, int size, String sortBy, Sort.Direction direction) {
        List<Long> projectIds = projectClient.getProjectIdsByOwner(ownerUserId);
        Page<Invoice> invoices = invoiceRepository.findByProjectIdIn(
                projectIds,
                PageRequest.of(page, size, Sort.by(direction, sortBy)));
        return invoices.map(this::mapToResponse);
    }
    public Page<InvoiceResponseDto> getInvoicesByStatusAndOwnerPaginated(
            Long ownerUserId,
            InvoiceStatus status,
            int page,
            int size) {

        List<Long> projectIds =
                projectClient.getProjectIdsByOwner(ownerUserId);

        if (projectIds.isEmpty()) {
            return Page.empty();
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "issueDate")
        );

        return invoiceRepository.findByStatusAndProjectIdIn(
                        status,
                        projectIds,
                        pageable)
                .map(this::mapToResponse);
    }

    // ── DEVELOPER: invoices for all projects they are assigned to ─────────────
    // A developer is in a project if they have an assigned task there.
    // The project-service exposes GET /api/projects (scoped) which, for a DEVELOPER,
    // already returns only their projects. We call that endpoint to get the ids.

    public List<InvoiceResponseDto> getInvoicesByDeveloper(Long developerUserId) {
        List<Long> projectIds = projectClient.getProjectIdsForDeveloper(developerUserId);
        return invoiceRepository.findByProjectIdIn(projectIds).stream().map(this::mapToResponse).toList();
    }

    public Page<InvoiceResponseDto> getInvoicesByDeveloperPaginated(
            Long developerUserId, int page, int size, String sortBy, Sort.Direction direction) {
        List<Long> projectIds = projectClient.getProjectIdsForDeveloper(developerUserId);
        Page<Invoice> invoices = invoiceRepository.findByProjectIdIn(
                projectIds,
                PageRequest.of(page, size, Sort.by(direction, sortBy)));
        return invoices.map(this::mapToResponse);
    }
    public Page<InvoiceResponseDto> getInvoicesByStatusAndDeveloperPaginated(
            Long developerUserId,
            InvoiceStatus status,
            int page,
            int size) {

        List<Long> projectIds =
                projectClient.getProjectIdsForDeveloper(developerUserId);

        if (projectIds.isEmpty()) {
            return Page.empty();
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "issueDate")
        );

        return invoiceRepository.findByStatusAndProjectIdIn(
                        status,
                        projectIds,
                        pageable)
                .map(this::mapToResponse);
    }

    // ── CLIENT: invoices for their project ────────────────────────────────────

    public List<InvoiceResponseDto> getInvoicesByClient(Long clientUserId) {
        List<Long> projectIds = projectClient.getProjectIdsByClient(clientUserId);
        return invoiceRepository.findByProjectIdIn(projectIds).stream().map(this::mapToResponse).toList();
    }

    public Page<InvoiceResponseDto> getInvoicesByClientPaginated(
            Long clientUserId, int page, int size, String sortBy, Sort.Direction direction) {
        List<Long> projectIds = projectClient.getProjectIdsByClient(clientUserId);
        Page<Invoice> invoices = invoiceRepository.findByProjectIdIn(
                projectIds,
                PageRequest.of(page, size, Sort.by(direction, sortBy)));
        return invoices.map(this::mapToResponse);
    }

    public Page<InvoiceResponseDto> getInvoicesByStatusAndClientPaginated(
            Long clientId,
            InvoiceStatus status,
            int page,
            int size) {

        List<Long> projectIds =
                projectClient.getProjectIdsByClient(clientId);

        if (projectIds.isEmpty()) {
            return Page.empty();
        }

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(Sort.Direction.DESC, "issueDate")
        );

        return invoiceRepository.findByStatusAndProjectIdIn(
                        status,
                        projectIds,
                        pageable)
                .map(this::mapToResponse);
    }
    // ── Shared helpers ────────────────────────────────────────────────────────

    private Double calculateTotalAmount(Invoice invoice) {
        double hours = invoice.getTotalHours() != null ? invoice.getTotalHours() : 0.0;
        double rate = invoice.getHourlyRate() != null ? invoice.getHourlyRate() : 0.0;
        double extra = invoice.getExtraCosts() != null ? invoice.getExtraCosts() : 0.0;

        return hours * rate + extra;
    }
    private TimeEntryResponseDto mapTimeEntry(TimeEntry entry) {
        return new TimeEntryResponseDto(
                entry.getTimeEntryId(),
                entry.getProjectId(),
                entry.getUserId(),
                entry.getInvoice().getInvoiceId(),
                entry.getHours(),
                entry.getDescription(),
                entry.getWorkDate()
        );
    }
    private InvoiceResponseDto mapToResponse(Invoice invoice) {
        List<TimeEntryResponseDto> entries =
                invoice.getTimeEntries().stream()
                        .map(this::mapTimeEntry)
                        .toList();
        return new InvoiceResponseDto(
                invoice.getInvoiceId(),
                invoice.getProjectId(),
                invoice.getIssueDate(),
                invoice.getTotalHours(),
                invoice.getHourlyRate(),
                invoice.getExtraCosts(),
                invoice.getTotalAmount(),
                invoice.getStatus(),
                invoice.getClientComment(),
                entries
        );
    }

}