package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.service.TimeEntryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/time-entries")
public class TimeEntryController {

    private final TimeEntryService timeEntryService;

    public TimeEntryController(TimeEntryService timeEntryService) {
        this.timeEntryService = timeEntryService;
    }

    @GetMapping
    public List<TimeEntryResponseDto> getAllTimeEntries() {
        return timeEntryService.getAllTimeEntries();
    }

    @GetMapping("/{id}")
    public TimeEntryResponseDto getTimeEntryById(@PathVariable Long id) {
        return timeEntryService.getTimeEntryById(id);
    }

    @GetMapping("/project/{projectId}")
    public List<TimeEntryResponseDto> getTimeEntriesByProject(@PathVariable Long projectId) {
        return timeEntryService.getTimeEntriesByProjectId(projectId);
    }

    @GetMapping("/invoice/{invoiceId}")
    public List<TimeEntryResponseDto> getTimeEntriesByInvoice(@PathVariable Long invoiceId) {
        return timeEntryService.getTimeEntriesByInvoiceId(invoiceId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TimeEntryResponseDto createTimeEntry(@Valid @RequestBody TimeEntryCreateDto dto) {
        return timeEntryService.createTimeEntry(dto);
    }

    @PutMapping("/{id}")
    public TimeEntryResponseDto updateTimeEntry(@PathVariable Long id,
                                                @Valid @RequestBody TimeEntryUpdateDto dto) {
        return timeEntryService.updateTimeEntry(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTimeEntry(@PathVariable Long id) {
        timeEntryService.deleteTimeEntry(id);
    }

    //Pagination & sorting ───────────────────────────────────
    // GET /api/time-entries/invoice/{invoiceId}/paginated?page=0&size=10&sortBy=workDate&direction=DESC
    @GetMapping("/invoice/{invoiceId}/paginated")
    public ResponseEntity<Page<TimeEntryResponseDto>> getByInvoicePaginated(
            @PathVariable Long invoiceId,
            @RequestParam(defaultValue = "0")          int page,
            @RequestParam(defaultValue = "10")         int size,
            @RequestParam(defaultValue = "workDate")   String sortBy,
            @RequestParam(defaultValue = "DESC")       Sort.Direction direction) {
        return ResponseEntity.ok(
                timeEntryService.getTimeEntriesByInvoicePaginated(invoiceId, page, size, sortBy, direction));
    }

    // GET /api/time-entries/user/{userId}/paginated
    @GetMapping("/user/{userId}/paginated")
    public ResponseEntity<Page<TimeEntryResponseDto>> getByUserPaginated(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0")          int page,
            @RequestParam(defaultValue = "10")         int size,
            @RequestParam(defaultValue = "workDate")   String sortBy,
            @RequestParam(defaultValue = "DESC")       Sort.Direction direction) {
        return ResponseEntity.ok(
                timeEntryService.getTimeEntriesByUserPaginated(userId, page, size, sortBy, direction));
    }

    // Batch create ───────────────────────────────────────────
    // POST /api/time-entries/batch
    @PostMapping("/batch")
    public ResponseEntity<List<TimeEntryResponseDto>> createBatch(
            @Valid @RequestBody List<TimeEntryCreateDto> dtos) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(timeEntryService.createTimeEntriesBatch(dtos));
    }

    // Date range filter within an invoice ────────────────────
    // GET /api/time-entries/invoice/{invoiceId}/date-range?from=2024-01-01&to=2024-01-31
    @GetMapping("/invoice/{invoiceId}/date-range")
    public ResponseEntity<List<TimeEntryResponseDto>> getByDateRange(
            @PathVariable Long invoiceId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date to) {
        return ResponseEntity.ok(timeEntryService.getTimeEntriesByDateRange(invoiceId, from, to));
    }

    // Description keyword search ─────────────────────────────
    // GET /api/time-entries/invoice/{invoiceId}/search?keyword=frontend
    @GetMapping("/invoice/{invoiceId}/search")
    public ResponseEntity<List<TimeEntryResponseDto>> searchByDescription(
            @PathVariable Long invoiceId,
            @RequestParam String keyword) {
        return ResponseEntity.ok(timeEntryService.searchByDescription(invoiceId, keyword));
    }

    // All entries for a user across projects ────────────────
    // GET /api/time-entries/user/{userId}
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<TimeEntryResponseDto>> getByUser(@PathVariable Long userId) {
        return ResponseEntity.ok(timeEntryService.getTimeEntriesByUser(userId));
    }

    // Hours per user for an invoice (aggregate) ─────────────
    // GET /api/time-entries/invoice/{invoiceId}/hours-per-user
    @GetMapping("/invoice/{invoiceId}/hours-per-user")
    public ResponseEntity<Map<Long, Double>> getHoursPerUser(@PathVariable Long invoiceId) {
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