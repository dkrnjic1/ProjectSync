package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.InvoiceCreateDto;
import ba.etf.nwt.billingservice.dto.InvoiceResponseDto;
import ba.etf.nwt.billingservice.dto.InvoiceStatusUpdateDto;
import ba.etf.nwt.billingservice.dto.InvoiceUpdateDto;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import ba.etf.nwt.billingservice.service.InvoiceService;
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
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public List<InvoiceResponseDto> getAllInvoices() {
        return invoiceService.getAllInvoices();
    }

    @GetMapping("/{id}")
    public InvoiceResponseDto getInvoiceById(@PathVariable Long id) {
        return invoiceService.getInvoiceById(id);
    }

    @GetMapping("/project/{projectId}")
    public List<InvoiceResponseDto> getInvoicesByProject(@PathVariable Long projectId) {
        return invoiceService.getInvoicesByProjectId(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponseDto createInvoice(@Valid @RequestBody InvoiceCreateDto dto) {
        return invoiceService.createInvoice(dto);
    }

    @PutMapping("/{id}")
    public InvoiceResponseDto updateInvoice(@PathVariable Long id,
                                            @Valid @RequestBody InvoiceUpdateDto dto) {
        return invoiceService.updateInvoice(id, dto);
    }

    @PatchMapping("/{id}/status")
    public InvoiceResponseDto updateInvoiceStatus(@PathVariable Long id,
                                                  @Valid @RequestBody InvoiceStatusUpdateDto dto) {
        return invoiceService.updateInvoiceStatus(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInvoice(@PathVariable Long id) {
        invoiceService.deleteInvoice(id);
    }

    //Pagination & sorting ───────────────────────────────────
    // GET /api/invoices/paginated?page=0&size=10&sortBy=issueDate&direction=DESC
    @GetMapping("/paginated")
    public ResponseEntity<Page<InvoiceResponseDto>> getInvoicesPaginated(
            @RequestParam(defaultValue = "0")          int page,
            @RequestParam(defaultValue = "10")         int size,
            @RequestParam(defaultValue = "issueDate")  String sortBy,
            @RequestParam(defaultValue = "DESC")       Sort.Direction direction) {
        return ResponseEntity.ok(invoiceService.getInvoicesPaginated(page, size, sortBy, direction));
    }

    // GET /api/invoices/project/{projectId}/paginated
    @GetMapping("/project/{projectId}/paginated")
    public ResponseEntity<Page<InvoiceResponseDto>> getByProjectPaginated(
            @PathVariable Long projectId,
            @RequestParam(defaultValue = "0")          int page,
            @RequestParam(defaultValue = "10")         int size,
            @RequestParam(defaultValue = "issueDate")  String sortBy,
            @RequestParam(defaultValue = "DESC")       Sort.Direction direction) {
        return ResponseEntity.ok(
                invoiceService.getInvoicesByProjectPaginated(projectId, page, size, sortBy, direction));
    }

    // GET /api/invoices/status/{status}/paginated?page=0&size=10
    @GetMapping("/status/{status}/paginated")
    public ResponseEntity<Page<InvoiceResponseDto>> getByStatusPaginated(
            @PathVariable InvoiceStatus status,
            @RequestParam(defaultValue = "0")  int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(invoiceService.getInvoicesByStatusPaginated(status, page, size));
    }

    // PATCH — JSON Merge Patch ───────────────────────────────
    // PATCH /api/invoices/{id}   Content-Type: application/merge-patch+json
    // Body: { "hourlyRate": 75.0 }  — only present keys are applied
    @PatchMapping(value = "/{id}", consumes = "application/merge-patch+json")
    public ResponseEntity<InvoiceResponseDto> patchInvoice(
            @PathVariable Long id,
            @RequestBody Map<String, Object> patch) {
        return ResponseEntity.ok(invoiceService.patchInvoice(id, patch));
    }

    // Batch create ───────────────────────────────────────────
    // POST /api/invoices/batch
    @PostMapping("/batch")
    public ResponseEntity<List<InvoiceResponseDto>> createBatch(
            @Valid @RequestBody List<InvoiceCreateDto> dtos) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(invoiceService.createInvoicesBatch(dtos));
    }

    // Entity graph — invoice with time entries ───────────────
    // GET /api/invoices/{id}/with-entries
    @GetMapping("/{id}/with-entries")
    public ResponseEntity<InvoiceResponseDto> getWithTimeEntries(@PathVariable Long id) {
        return ResponseEntity.ok(invoiceService.getInvoiceWithTimeEntries(id));
    }

    // GET /api/invoices/project/{projectId}/with-entries
    @GetMapping("/project/{projectId}/with-entries")
    public ResponseEntity<List<InvoiceResponseDto>> getByProjectWithTimeEntries(
            @PathVariable Long projectId) {
        return ResponseEntity.ok(invoiceService.getInvoicesByProjectWithTimeEntries(projectId));
    }

    // Transactional delete with time entries ─────────────────
    // DELETE /api/invoices/{id}/with-entries
    @DeleteMapping("/{id}/with-entries")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteWithTimeEntries(@PathVariable Long id) {
        invoiceService.deleteInvoiceWithTimeEntries(id);
    }

    // Bulk status update ────────────────────────────────────
    // POST /api/invoices/project/{projectId}/bulk-status
    // Body: { "fromStatus": "PENDING", "toStatus": "APPROVED" }
    @PostMapping("/project/{projectId}/bulk-status")
    public ResponseEntity<Map<String, Integer>> bulkUpdateStatus(
            @PathVariable Long projectId,
            @RequestBody Map<InvoiceStatus, InvoiceStatus> body) {
        int updated = invoiceService.bulkUpdateProjectInvoiceStatus(
                projectId, body.get("fromStatus"), body.get("toStatus"));
        return ResponseEntity.ok(Map.of("updated", updated));
    }

    // Custom JPQL filters ───────────────────────────────────
    // GET /api/invoices/status/{status}
    @GetMapping("/status/{status}")
    public ResponseEntity<List<InvoiceResponseDto>> getByStatus(@PathVariable InvoiceStatus status) {
        return ResponseEntity.ok(invoiceService.getInvoicesByStatus(status));
    }

    // GET /api/invoices/date-range?from=2024-01-01&to=2024-12-31
    /*@GetMapping("/date-range")
    public ResponseEntity<List<InvoiceResponseDto>> getByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date to) {
        return ResponseEntity.ok(invoiceService.getInvoicesByDateRange(from, to));
    }*/

    // GET /api/invoices/above-amount?minAmount=1000
    @GetMapping("/above-amount")
    public ResponseEntity<List<InvoiceResponseDto>> getAboveAmount(
            @RequestParam Double minAmount) {
        return ResponseEntity.ok(invoiceService.getInvoicesAboveAmount(minAmount));
    }

    // ── NON-TRIVIAL 8: Revenue summary ───────────────────────────────────────
    // GET /api/invoices/revenue-summary
    @GetMapping("/revenue-summary")
    public ResponseEntity<Map<Long, Map<String, Object>>> getRevenueSummary() {
        return ResponseEntity.ok(invoiceService.getRevenueSummaryPerProject());
    }
}