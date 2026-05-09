package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.*;

@Service
@Transactional
public class TimeEntryService {

    private final TimeEntryRepository timeEntryRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceService invoiceService;

    public TimeEntryService(TimeEntryRepository timeEntryRepository,
                            InvoiceRepository invoiceRepository,
                            InvoiceService invoiceService) {
        this.timeEntryRepository = timeEntryRepository;
        this.invoiceRepository = invoiceRepository;
        this.invoiceService = invoiceService;
    }

    public List<TimeEntryResponseDto> getAllTimeEntries() {
        return timeEntryRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TimeEntryResponseDto getTimeEntryById(Long id) {
        TimeEntry entry = timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("TimeEntry with id " + id + " not found"));

        return mapToResponse(entry);
    }

    public List<TimeEntryResponseDto> getTimeEntriesByProjectId(Long projectId) {
        return timeEntryRepository.findByProjectId(projectId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<TimeEntryResponseDto> getTimeEntriesByInvoiceId(Long invoiceId) {
        return timeEntryRepository.findByInvoice_InvoiceId(invoiceId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TimeEntryResponseDto createTimeEntry(TimeEntryCreateDto dto) {

        Invoice invoice = invoiceRepository.findById(dto.getInvoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("Invoice with id " + dto.getInvoiceId() + " not found"));

        TimeEntry entry = new TimeEntry();
        entry.setProjectId(dto.getProjectId());
        entry.setUserId(dto.getUserId());
        entry.setInvoice(invoice);
        entry.setHours(dto.getHours());
        entry.setDescription(dto.getDescription());
        entry.setWorkDate(dto.getWorkDate());

        TimeEntry saved = timeEntryRepository.save(entry);

        invoiceService.recalculateInvoiceTotals(invoice.getInvoiceId());

        return mapToResponse(saved);
    }

    public TimeEntryResponseDto updateTimeEntry(Long id, TimeEntryUpdateDto dto) {

        TimeEntry entry = timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("TimeEntry with id " + id + " not found"));

        if (dto.getHours() != null) {
            entry.setHours(dto.getHours());
        }

        if (dto.getDescription() != null) {
            entry.setDescription(dto.getDescription());
        }

        TimeEntry updated = timeEntryRepository.save(entry);

        invoiceService.recalculateInvoiceTotals(updated.getInvoice().getInvoiceId());

        return mapToResponse(updated);
    }

    public void deleteTimeEntry(Long id) {

        TimeEntry entry = timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("TimeEntry with id " + id + " not found"));

        Long invoiceId = entry.getInvoice().getInvoiceId();

        timeEntryRepository.deleteById(id);

        invoiceService.recalculateInvoiceTotals(invoiceId);
    }

    // Pagination & sorting ───────────────────────────────────
    // Per-invoice and per-user paginated views, both sorted by workDate descending
    // by default. The caller can override the sort field and direction via params.

    public Page<TimeEntryResponseDto> getTimeEntriesByInvoicePaginated(Long invoiceId,
                                                                       int page, int size,
                                                                       String sortBy,
                                                                       Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return timeEntryRepository.findByInvoiceIdPaginated(invoiceId, pageable)
                .map(this::mapToResponse);
    }

    public Page<TimeEntryResponseDto> getTimeEntriesByUserPaginated(Long userId,
                                                                    int page, int size,
                                                                    String sortBy,
                                                                    Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return timeEntryRepository.findByUserIdPaginated(userId, pageable)
                .map(this::mapToResponse);
    }

    //Batch create — all-or-nothing transaction ─────────────
    // All time entries are saved inside one @Transactional boundary.
    // Every entry in the batch must reference the same invoice (validated here).
    // A single recalculation is run once at the end — not once per entry —
    // so we only recalculate after all entries are committed.

    public List<TimeEntryResponseDto> createTimeEntriesBatch(List<TimeEntryCreateDto> dtos) {

        if (dtos == null || dtos.isEmpty()) {
            throw new IllegalArgumentException("Batch must contain at least one time entry");
        }

        // 1. Validate hours early
        for (TimeEntryCreateDto dto : dtos) {
            if (dto.getHours() == null || dto.getHours() <= 0) {
                throw new IllegalArgumentException("All time entries must have positive hours");
            }
        }

        // 2. Collect invoice IDs
        Set<Long> invoiceIds = dtos.stream()
                .map(TimeEntryCreateDto::getInvoiceId)
                .collect(java.util.stream.Collectors.toSet());

        // 3. Fetch all invoices in ONE query
        List<Invoice> invoices = invoiceRepository.findAllById(invoiceIds);

        // 4. Validate all exist
        if (invoices.size() != invoiceIds.size()) {
            throw new ResourceNotFoundException("One or more invoices not found");
        }

        // 5. Map for fast lookup
        Map<Long, Invoice> invoiceMap = invoices.stream()
                .collect(java.util.stream.Collectors.toMap(Invoice::getInvoiceId, i -> i));

        List<TimeEntryResponseDto> results = new ArrayList<>();
        Set<Long> affectedInvoices = new java.util.LinkedHashSet<>();

        // 6. Create entries
        for (TimeEntryCreateDto dto : dtos) {

            Invoice invoice = invoiceMap.get(dto.getInvoiceId());

            TimeEntry entry = new TimeEntry();
            entry.setInvoice(invoice);
            entry.setProjectId(dto.getProjectId());
            entry.setUserId(dto.getUserId());
            entry.setHours(dto.getHours());
            entry.setDescription(dto.getDescription());
            entry.setWorkDate(dto.getWorkDate());

            TimeEntry saved = timeEntryRepository.save(entry);
            results.add(mapToResponse(saved));

            affectedInvoices.add(invoice.getInvoiceId());
        }

        // 7. Recalculate totals once per invoice
        affectedInvoices.forEach(invoiceService::recalculateInvoiceTotals);

        return results;
    }

    // Custom JPQL — filter by date range within an invoice ───

    public List<TimeEntryResponseDto> getTimeEntriesByDateRange(Long invoiceId,
                                                                Date from, Date to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both from and to dates are required");
        }
        if (from.after(to)) {
            throw new IllegalArgumentException("from date must not be after to date");
        }
        return timeEntryRepository.findByInvoiceIdAndWorkDateBetween(invoiceId, from, to)
                .stream().map(this::mapToResponse).toList();
    }

    //Custom JPQL — description keyword search ──────────────

    public List<TimeEntryResponseDto> searchByDescription(Long invoiceId, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("keyword must not be blank");
        }
        return timeEntryRepository.searchByDescription(invoiceId, keyword)
                .stream().map(this::mapToResponse).toList();
    }

    // Custom JPQL — user entries across all projects ─────────

    public List<TimeEntryResponseDto> getTimeEntriesByUser(Long userId) {
        return timeEntryRepository.findByUserId(userId)
                .stream().map(this::mapToResponse).toList();
    }

    // Aggregate — hours per user for an invoice ─────────────
    // Uses a GROUP BY custom JPQL — not expressible as a derived method.
    // Returns a map of userId → totalHours, useful for billing breakdowns.

    public Map<Long, Double> getHoursPerUserForInvoice(Long invoiceId) {
        if (!invoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException("Invoice with id " + invoiceId + " not found");
        }
        Map<Long, Double> result = new LinkedHashMap<>();
        for (Object[] row : timeEntryRepository.getTotalHoursPerUserForInvoice(invoiceId)) {
            result.put((Long) row[0], (Double) row[1]);
        }
        return result;
    }

    // Transactional reassign — move entries to another invoice
    // Moves all time entries from one invoice to another and recalculates both
    // invoices' totals inside a single transaction. Both recalculations must
    // succeed or both invoices remain unchanged.

    /*public int reassignTimeEntriesToInvoice(Long fromInvoiceId, Long toInvoiceId) {
        if (!invoiceRepository.existsById(fromInvoiceId)) {
            throw new ResourceNotFoundException("Invoice with id " + fromInvoiceId + " not found");
        }
        if (!invoiceRepository.existsById(toInvoiceId)) {
            throw new ResourceNotFoundException("Invoice with id " + toInvoiceId + " not found");
        }

        List<TimeEntry> entries = timeEntryRepository.findByInvoiceId(fromInvoiceId);
        if (entries.isEmpty()) {
            return 0;
        }

        entries.forEach(e -> e.setInvoiceId(toInvoiceId));
        timeEntryRepository.saveAll(entries);

        // Recalculate both invoices — still inside the same @Transactional boundary
        invoiceService.recalculateInvoiceTotals(fromInvoiceId);
        invoiceService.recalculateInvoiceTotals(toInvoiceId);

        return entries.size();
    }*/

    // ── Mapping ───────────────────────────────────────────────────────────────

    private TimeEntryResponseDto mapToResponse(TimeEntry entry) {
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

}