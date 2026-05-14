package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.security.SecurityUtils;
import ba.etf.nwt.billingservice.service.TimeEntryAuthorizationService;
import ba.etf.nwt.billingservice.service.TimeEntryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/time-entries")
@RequiredArgsConstructor
public class TimeEntryController {

    private final TimeEntryService timeEntryService;
    private final TimeEntryAuthorizationService authz;

    // ─── Read endpoints ───────────────────────────────────────────────────────

    /**
     * GET /api/time-entries
     *
     * ADMIN      → all time entries
     * LEAD       → entries for projects they own
     * DEVELOPER  → only their own entries
     * CLIENT     → forbidden (use /project/{projectId} or /invoice/{invoiceId})
     */
    @GetMapping
    public List<TimeEntryResponseDto> getAllTimeEntries() {
        if (SecurityUtils.isAdmin()) {
            return timeEntryService.getAllTimeEntries();
        }
        if (SecurityUtils.isLead()) {
            return timeEntryService.getTimeEntriesByProjectOwner(SecurityUtils.currentUserId());
        }
        if (SecurityUtils.isDeveloper()) {
            return timeEntryService.getTimeEntriesByUser(SecurityUtils.currentUserId());
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Clients must use /project/{projectId} or /invoice/{invoiceId} endpoints");
    }

    /**
     * GET /api/time-entries/{id}
     * ADMIN, owning DEVELOPER, owning LEAD (by project), CLIENT (by project).
     */
    @GetMapping("/{id}")
    public TimeEntryResponseDto getTimeEntryById(@PathVariable Long id) {
        authz.assertCanReadTimeEntry(id);
        return timeEntryService.getTimeEntryById(id);
    }

    /**
     * GET /api/time-entries/project/{projectId}
     * ADMIN, owning LEAD, CLIENT of the project.
     * DEVELOPER is excluded — they access their own entries via /user/{userId}.
     */
    @GetMapping("/project/{projectId}")
    public List<TimeEntryResponseDto> getTimeEntriesByProject(@PathVariable Long projectId) {
        authz.assertCanReadByProject(projectId);
        return timeEntryService.getTimeEntriesByProjectId(projectId);
    }

    /**
     * GET /api/time-entries/invoice/{invoiceId}
     * ADMIN, owning LEAD, CLIENT of the project.
     * DEVELOPER: only their own entries on this invoice.
     */
    @GetMapping("/invoice/{invoiceId}")
    public List<TimeEntryResponseDto> getTimeEntriesByInvoice(@PathVariable Long invoiceId) {
        authz.assertCanReadByInvoice(invoiceId);
        if (SecurityUtils.isDeveloper()) {
            // Developer sees only their own entries on this invoice
            return timeEntryService.getTimeEntriesByInvoiceAndUser(
                    invoiceId, SecurityUtils.currentUserId());
        }
        return timeEntryService.getTimeEntriesByInvoiceId(invoiceId);
    }

    /**
     * GET /api/time-entries/user/{userId}
     * ADMIN or the developer themselves.
     * LEAD can also call this but only sees entries on their own projects
     * (the service filters by project ownership).
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<TimeEntryResponseDto>> getByUser(@PathVariable Long userId) {
        authz.assertCanReadByUser(userId);
        if (SecurityUtils.isLead()) {
            // Lead sees entries by this user but only on projects they own
            return ResponseEntity.ok(
                    timeEntryService.getTimeEntriesByUserAndProjectOwner(
                            userId, SecurityUtils.currentUserId()));
        }
        return ResponseEntity.ok(timeEntryService.getTimeEntriesByUser(userId));
    }

    // ─── Create ───────────────────────────────────────────────────────────────

    /**
     * POST /api/time-entries
     * ADMIN or DEVELOPER — developer may only log their own work (userId == currentUserId).
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TimeEntryResponseDto createTimeEntry(@Valid @RequestBody TimeEntryCreateDto dto) {
        authz.assertCanCreateTimeEntry(dto.getUserId());
        return timeEntryService.createTimeEntry(dto);
    }

    /**
     * POST /api/time-entries/batch
     * Same rules as single create. Every entry in the batch must have userId == currentUserId
     * for a DEVELOPER. ADMIN may mix userIds.
     */
    @PostMapping("/batch")
    public ResponseEntity<List<TimeEntryResponseDto>> createBatch(
            @Valid @RequestBody List<TimeEntryCreateDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        if (SecurityUtils.isDeveloper()) {
            // Validate all entries belong to the current developer before touching the DB
            boolean mismatch = dtos.stream()
                    .anyMatch(dto -> !SecurityUtils.isCurrentUser(dto.getUserId()));
            if (mismatch) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Developers may only create time entries for themselves");
            }
        } else {
            // Validate role — only ADMIN passes through
            authz.assertCanCreateTimeEntry(dtos.get(0).getUserId());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(timeEntryService.createTimeEntriesBatch(dtos));
    }

    // ─── Update / Delete ──────────────────────────────────────────────────────

    /**
     * PUT /api/time-entries/{id}
     * ADMIN or the DEVELOPER who owns the entry.
     */
    @PutMapping("/{id}")
    public TimeEntryResponseDto updateTimeEntry(
            @PathVariable Long id,
            @Valid @RequestBody TimeEntryUpdateDto dto) {
        authz.assertCanUpdateTimeEntry(id);
        return timeEntryService.updateTimeEntry(id, dto);
    }

    /**
     * DELETE /api/time-entries/{id}
     * ADMIN or the DEVELOPER who owns the entry.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTimeEntry(@PathVariable Long id) {
        authz.assertCanDeleteTimeEntry(id);
        timeEntryService.deleteTimeEntry(id);
    }

    // ─── Pagination ───────────────────────────────────────────────────────────

    /**
     * GET /api/time-entries/invoice/{invoiceId}/paginated
     * Same visibility rules as GET /invoice/{invoiceId}.
     */
    @GetMapping("/invoice/{invoiceId}/paginated")
    public ResponseEntity<Page<TimeEntryResponseDto>> getByInvoicePaginated(
            @PathVariable Long invoiceId,
            @RequestParam(defaultValue = "0")        int page,
            @RequestParam(defaultValue = "10")       int size,
            @RequestParam(defaultValue = "workDate") String sortBy,
            @RequestParam(defaultValue = "DESC")     Sort.Direction direction) {
        authz.assertCanReadByInvoice(invoiceId);
        if (SecurityUtils.isDeveloper()) {
            return ResponseEntity.ok(
                    timeEntryService.getTimeEntriesByInvoiceAndUserPaginated(
                            invoiceId, SecurityUtils.currentUserId(), page, size, sortBy, direction));
        }
        return ResponseEntity.ok(
                timeEntryService.getTimeEntriesByInvoicePaginated(invoiceId, page, size, sortBy, direction));
    }

    /**
     * GET /api/time-entries/user/{userId}/paginated
     * ADMIN, the developer themselves, or LEAD (filtered to own projects).
     */
    @GetMapping("/user/{userId}/paginated")
    public ResponseEntity<Page<TimeEntryResponseDto>> getByUserPaginated(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0")        int page,
            @RequestParam(defaultValue = "10")       int size,
            @RequestParam(defaultValue = "workDate") String sortBy,
            @RequestParam(defaultValue = "DESC")     Sort.Direction direction) {
        authz.assertCanReadByUser(userId);
        if (SecurityUtils.isLead()) {
            return ResponseEntity.ok(
                    timeEntryService.getTimeEntriesByUserAndProjectOwnerPaginated(
                            userId, SecurityUtils.currentUserId(), page, size, sortBy, direction));
        }
        return ResponseEntity.ok(
                timeEntryService.getTimeEntriesByUserPaginated(userId, page, size, sortBy, direction));
    }

    // ─── Filters ──────────────────────────────────────────────────────────────

    /**
     * GET /api/time-entries/invoice/{invoiceId}/date-range
     * Same visibility rules as GET /invoice/{invoiceId}.
     */
    @GetMapping("/invoice/{invoiceId}/date-range")
    public ResponseEntity<List<TimeEntryResponseDto>> getByDateRange(
            @PathVariable Long invoiceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date to) {
        authz.assertCanReadByInvoice(invoiceId);
        if (SecurityUtils.isDeveloper()) {
            return ResponseEntity.ok(
                    timeEntryService.getTimeEntriesByDateRangeAndUser(
                            invoiceId, from, to, SecurityUtils.currentUserId()));
        }
        return ResponseEntity.ok(timeEntryService.getTimeEntriesByDateRange(invoiceId, from, to));
    }

    /**
     * GET /api/time-entries/invoice/{invoiceId}/search?keyword=
     * Same visibility rules as GET /invoice/{invoiceId}.
     */
    @GetMapping("/invoice/{invoiceId}/search")
    public ResponseEntity<List<TimeEntryResponseDto>> searchByDescription(
            @PathVariable Long invoiceId,
            @RequestParam String keyword) {
        authz.assertCanReadByInvoice(invoiceId);
        if (SecurityUtils.isDeveloper()) {
            return ResponseEntity.ok(
                    timeEntryService.searchByDescriptionAndUser(
                            invoiceId, keyword, SecurityUtils.currentUserId()));
        }
        return ResponseEntity.ok(timeEntryService.searchByDescription(invoiceId, keyword));
    }

    /**
     * GET /api/time-entries/invoice/{invoiceId}/hours-per-user
     * ADMIN, owning LEAD, CLIENT — aggregate view, not for developers.
     */
    @GetMapping("/invoice/{invoiceId}/hours-per-user")
    public ResponseEntity<Map<Long, Double>> getHoursPerUser(@PathVariable Long invoiceId) {
        authz.assertCanReadHoursPerUser(invoiceId);
        return ResponseEntity.ok(timeEntryService.getHoursPerUserForInvoice(invoiceId));
    }

    // Transactional reassign entries to another invoice ──────
    // POST /api/time-entries/reassign?fromInvoiceId=1&toInvoiceId=2
    /*@PostMapping("/reassign")
    public ResponseEntity<Map<String, Integer>> reassign(
            @RequestParam Long fromInvoiceId,
            @RequestParam Long toInvoiceId) {
        int moved = timeEntryService.reassignTimeEntriesToInvoice(fromInvoiceId, toInvoiceId);
        return ResponseEntity.ok(Map.of("moved", moved));
    }*/
}