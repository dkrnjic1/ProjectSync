package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.client.ProjectServiceClient;
import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TimeEntryService {

    private final TimeEntryRepository  timeEntryRepository;
    private final InvoiceRepository    invoiceRepository;
    private final InvoiceService       invoiceService;
    private final ProjectServiceClient projectClient;

    public List<TimeEntryResponseDto> getAllTimeEntries() {
        return timeEntryRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public TimeEntryResponseDto getTimeEntryById(Long id) {
        TimeEntry entry = timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TimeEntry with id " + id + " not found"));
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
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Invoice with id " + dto.getInvoiceId() + " not found"));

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
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TimeEntry with id " + id + " not found"));

        if (dto.getHours() != null)       entry.setHours(dto.getHours());
        if (dto.getDescription() != null) entry.setDescription(dto.getDescription());

        TimeEntry updated = timeEntryRepository.save(entry);
        invoiceService.recalculateInvoiceTotals(updated.getInvoice().getInvoiceId());

        return mapToResponse(updated);
    }

    public void deleteTimeEntry(Long id) {
        TimeEntry entry = timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TimeEntry with id " + id + " not found"));

        Long invoiceId = entry.getInvoice().getInvoiceId();
        timeEntryRepository.deleteById(id);
        invoiceService.recalculateInvoiceTotals(invoiceId);
    }

    public Page<TimeEntryResponseDto> getTimeEntriesByInvoicePaginated(
            Long invoiceId, int page, int size, String sortBy, Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return timeEntryRepository.findByInvoiceIdPaginated(invoiceId, pageable)
                .map(this::mapToResponse);
    }

    public Page<TimeEntryResponseDto> getTimeEntriesByUserPaginated(
            Long userId, int page, int size, String sortBy, Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return timeEntryRepository.findByUserIdPaginated(userId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public List<TimeEntryResponseDto> createTimeEntriesBatch(List<TimeEntryCreateDto> dtos) {
        if (dtos == null || dtos.isEmpty()) {
            throw new IllegalArgumentException("Batch must contain at least one time entry");
        }

        for (TimeEntryCreateDto dto : dtos) {
            if (dto.getHours() == null || dto.getHours() <= 0) {
                throw new IllegalArgumentException(
                        "All time entries must have positive hours");
            }
        }

        Set<Long> invoiceIds = dtos.stream()
                .map(TimeEntryCreateDto::getInvoiceId)
                .collect(Collectors.toSet());

        List<Invoice> invoices = invoiceRepository.findAllById(invoiceIds);
        if (invoices.size() != invoiceIds.size()) {
            throw new ResourceNotFoundException("One or more invoices not found");
        }

        Map<Long, Invoice> invoiceMap = invoices.stream()
                .collect(Collectors.toMap(Invoice::getInvoiceId, i -> i));

        List<TimeEntryResponseDto> results = new ArrayList<>();
        Set<Long> affectedInvoices = new java.util.LinkedHashSet<>();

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

        affectedInvoices.forEach(invoiceService::recalculateInvoiceTotals);

        return results;
    }

    public List<TimeEntryResponseDto> getTimeEntriesByDateRange(
            Long invoiceId, Date from, Date to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both from and to dates are required");
        }
        if (from.after(to)) {
            throw new IllegalArgumentException("from date must not be after to date");
        }
        return timeEntryRepository.findByInvoiceIdAndWorkDateBetween(invoiceId, from, to)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<TimeEntryResponseDto> searchByDescription(Long invoiceId, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("keyword must not be blank");
        }
        return timeEntryRepository.searchByDescription(invoiceId, keyword)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public List<TimeEntryResponseDto> getTimeEntriesByUser(Long userId) {
        return timeEntryRepository.findByUserId(userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    public Map<Long, Double> getHoursPerUserForInvoice(Long invoiceId) {
        if (!invoiceRepository.existsById(invoiceId)) {
            throw new ResourceNotFoundException(
                    "Invoice with id " + invoiceId + " not found");
        }
        Map<Long, Double> result = new LinkedHashMap<>();
        for (Object[] row : timeEntryRepository.getTotalHoursPerUserForInvoice(invoiceId)) {
            result.put((Long) row[0], (Double) row[1]);
        }
        return result;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // scoped methods — required by the authorized controller
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * GET / for LEAD — all time entries across all projects they own.
     * Resolves owned project IDs via Feign, then queries locally.
     */
    public List<TimeEntryResponseDto> getTimeEntriesByProjectOwner(Long ownerUserId) {
        List<Long> projectIds = projectClient.getProjectIdsByOwner(ownerUserId);
        if (projectIds.isEmpty()) return List.of();
        return timeEntryRepository.findByProjectIdIn(projectIds)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /invoice/{invoiceId} for DEVELOPER — their own entries on this invoice only.
     */
    public List<TimeEntryResponseDto> getTimeEntriesByInvoiceAndUser(
            Long invoiceId, Long userId) {
        return timeEntryRepository.findByInvoiceIdAndUserId(invoiceId, userId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /invoice/{invoiceId}/paginated for DEVELOPER.
     */
    public Page<TimeEntryResponseDto> getTimeEntriesByInvoiceAndUserPaginated(
            Long invoiceId, Long userId,
            int page, int size, String sortBy, Sort.Direction direction) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return timeEntryRepository.findByInvoiceIdAndUserIdPaginated(invoiceId, userId, pageable)
                .map(this::mapToResponse);
    }

    /**
     * GET /user/{userId} for LEAD — entries by a developer but restricted to
     * projects that the LEAD owns. Resolves owned project IDs via Feign.
     */
    public List<TimeEntryResponseDto> getTimeEntriesByUserAndProjectOwner(
            Long userId, Long ownerUserId) {
        List<Long> projectIds = projectClient.getProjectIdsByOwner(ownerUserId);
        if (projectIds.isEmpty()) return List.of();
        return timeEntryRepository.findByUserIdAndProjectIdIn(userId, projectIds)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /user/{userId}/paginated for LEAD.
     */
    public Page<TimeEntryResponseDto> getTimeEntriesByUserAndProjectOwnerPaginated(
            Long userId, Long ownerUserId,
            int page, int size, String sortBy, Sort.Direction direction) {
        List<Long> projectIds = projectClient.getProjectIdsByOwner(ownerUserId);
        if (projectIds.isEmpty()) {
            return Page.empty(PageRequest.of(page, size));
        }
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        return timeEntryRepository.findByUserIdAndProjectIdIn(userId, projectIds, pageable)
                .map(this::mapToResponse);
    }

    /**
     * GET /invoice/{invoiceId}/date-range for DEVELOPER — their entries in the date range.
     */
    public List<TimeEntryResponseDto> getTimeEntriesByDateRangeAndUser(
            Long invoiceId, Date from, Date to, Long userId) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Both from and to dates are required");
        }
        if (from.after(to)) {
            throw new IllegalArgumentException("from date must not be after to date");
        }
        return timeEntryRepository.findByInvoiceIdAndUserIdAndWorkDateBetween(
                        invoiceId, userId, from, to)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    /**
     * GET /invoice/{invoiceId}/search for DEVELOPER — keyword search in their entries only.
     */
    public List<TimeEntryResponseDto> searchByDescriptionAndUser(
            Long invoiceId, String keyword, Long userId) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("keyword must not be blank");
        }
        return timeEntryRepository.searchByDescriptionAndUser(invoiceId, userId, keyword)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // Private helpers
    // ═══════════════════════════════════════════════════════════════════════════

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