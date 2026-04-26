package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.dto.InvoiceCreateDto;
import ba.etf.nwt.billingservice.dto.InvoiceResponseDto;
import ba.etf.nwt.billingservice.dto.InvoiceStatusUpdateDto;
import ba.etf.nwt.billingservice.dto.InvoiceUpdateDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.exception.DuplicateResourceException;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Transactional
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final TimeEntryRepository timeEntryRepository;

    public InvoiceService(InvoiceRepository invoiceRepository,
                          TimeEntryRepository timeEntryRepository) {
        this.invoiceRepository = invoiceRepository;
        this.timeEntryRepository = timeEntryRepository;
    }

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
        invoice.setIssueDate(dto.getIssueDate());
        invoice.setHourlyRate(dto.getHourlyRate());
        invoice.setExtraCosts(dto.getExtraCosts());

        invoice.setTotalHours(0.0);
        invoice.setStatus("PENDING");
        invoice.setClientComment(null);

        invoice.setTotalAmount(calculateTotalAmount(invoice));

        Invoice saved = invoiceRepository.save(invoice);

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

        String status = dto.getStatus().toUpperCase();

        if (!status.equals("PENDING") && !status.equals("APPROVED") && !status.equals("REJECTED")) {
            throw new DuplicateResourceException("Invalid status. Allowed: PENDING, APPROVED, REJECTED");
        }

        invoice.setStatus(status);

        if (dto.getClientComment() != null) {
            invoice.setClientComment(dto.getClientComment());
        }

        Invoice updated = invoiceRepository.save(invoice);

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

        List<TimeEntry> entries = timeEntryRepository.findByInvoiceId(invoiceId);

        double totalHours = entries.stream()
                .mapToDouble(TimeEntry::getHours)
                .sum();

        invoice.setTotalHours(totalHours);
        invoice.setTotalAmount(calculateTotalAmount(invoice));

        invoiceRepository.save(invoice);
    }

    private Double calculateTotalAmount(Invoice invoice) {
        double hours = invoice.getTotalHours() != null ? invoice.getTotalHours() : 0.0;
        double rate = invoice.getHourlyRate() != null ? invoice.getHourlyRate() : 0.0;
        double extra = invoice.getExtraCosts() != null ? invoice.getExtraCosts() : 0.0;

        return hours * rate + extra;
    }

    private InvoiceResponseDto mapToResponse(Invoice invoice) {
        return new InvoiceResponseDto(
                invoice.getInvoiceId(),
                invoice.getProjectId(),
                invoice.getIssueDate(),
                invoice.getTotalHours(),
                invoice.getHourlyRate(),
                invoice.getExtraCosts(),
                invoice.getTotalAmount(),
                invoice.getStatus(),
                invoice.getClientComment()
        );
    }
}