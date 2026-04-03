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

import java.util.List;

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
        return timeEntryRepository.findByInvoiceId(invoiceId)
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
        entry.setInvoiceId(dto.getInvoiceId());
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

        invoiceService.recalculateInvoiceTotals(updated.getInvoiceId());

        return mapToResponse(updated);
    }

    public void deleteTimeEntry(Long id) {

        TimeEntry entry = timeEntryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("TimeEntry with id " + id + " not found"));

        Long invoiceId = entry.getInvoiceId();

        timeEntryRepository.deleteById(id);

        invoiceService.recalculateInvoiceTotals(invoiceId);
    }

    private TimeEntryResponseDto mapToResponse(TimeEntry entry) {
        return new TimeEntryResponseDto(
                entry.getTimeEntryId(),
                entry.getProjectId(),
                entry.getUserId(),
                entry.getInvoiceId(),
                entry.getHours(),
                entry.getDescription(),
                entry.getWorkDate()
        );
    }
}