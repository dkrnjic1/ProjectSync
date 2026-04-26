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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private TimeEntryRepository timeEntryRepository;

    @InjectMocks
    private InvoiceService invoiceService;

    private Invoice invoice;
    private InvoiceResponseDto responseDto;

    @BeforeEach
    void setUp() {
        invoice = new Invoice();
        invoice.setInvoiceId(1L);
        invoice.setProjectId(10L);
        invoice.setIssueDate(new Date());
        invoice.setTotalHours(8.0);
        invoice.setHourlyRate(50.0);
        invoice.setExtraCosts(100.0);
        invoice.setTotalAmount(500.0);   // 8 * 50 + 100
        invoice.setStatus("PENDING");
        invoice.setClientComment(null);
    }

    // ── getAllInvoices ────────────────────────────────────────────────────────

    @Test
    void getAllInvoices_returnsListOfResponseDtos() {
        when(invoiceRepository.findAll()).thenReturn(List.of(invoice));

        List<InvoiceResponseDto> result = invoiceService.getAllInvoices();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInvoiceId()).isEqualTo(1L);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
        assertThat(result.get(0).getStatus()).isEqualTo("PENDING");
    }

    @Test
    void getAllInvoices_returnsEmptyListWhenNone() {
        when(invoiceRepository.findAll()).thenReturn(List.of());

        List<InvoiceResponseDto> result = invoiceService.getAllInvoices();

        assertThat(result).isEmpty();
    }

    // ── getInvoiceById ────────────────────────────────────────────────────────

    @Test
    void getInvoiceById_returnsResponseDtoWhenFound() {
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        InvoiceResponseDto result = invoiceService.getInvoiceById(1L);

        assertThat(result.getInvoiceId()).isEqualTo(1L);
        assertThat(result.getTotalAmount()).isEqualTo(500.0);
    }

    @Test
    void getInvoiceById_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.getInvoiceById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ── getInvoicesByProjectId ────────────────────────────────────────────────

    @Test
    void getInvoicesByProjectId_returnsMatchingInvoices() {
        when(invoiceRepository.findByProjectId(10L)).thenReturn(List.of(invoice));

        List<InvoiceResponseDto> result = invoiceService.getInvoicesByProjectId(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
    }

    @Test
    void getInvoicesByProjectId_returnsEmptyListWhenNoMatch() {
        when(invoiceRepository.findByProjectId(999L)).thenReturn(List.of());

        assertThat(invoiceService.getInvoicesByProjectId(999L)).isEmpty();
    }

    // ── createInvoice ─────────────────────────────────────────────────────────

    @Test
    void createInvoice_savesInvoiceWithDefaultsAndReturnsDto() {
        InvoiceCreateDto dto = new InvoiceCreateDto();
        dto.setProjectId(10L);
        dto.setIssueDate(new Date());
        dto.setHourlyRate(50.0);
        dto.setExtraCosts(100.0);

        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setInvoiceId(1L);
            return saved;
        });

        InvoiceResponseDto result = invoiceService.createInvoice(dto);

        assertThat(result.getStatus()).isEqualTo("PENDING");
        assertThat(result.getTotalHours()).isEqualTo(0.0);
        // totalAmount = 0 * 50 + 100 = 100
        assertThat(result.getTotalAmount()).isEqualTo(100.0);
        assertThat(result.getClientComment()).isNull();
        verify(invoiceRepository).save(any(Invoice.class));
    }

    @Test
    void createInvoice_calculatesTotalAmountCorrectly() {
        InvoiceCreateDto dto = new InvoiceCreateDto();
        dto.setProjectId(5L);
        dto.setIssueDate(new Date());
        dto.setHourlyRate(100.0);
        dto.setExtraCosts(200.0);

        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setInvoiceId(2L);
            return saved;
        });

        InvoiceResponseDto result = invoiceService.createInvoice(dto);

        // totalHours=0, rate=100, extra=200 → total=200
        assertThat(result.getTotalAmount()).isEqualTo(200.0);
    }

    // ── updateInvoice ─────────────────────────────────────────────────────────

    @Test
    void updateInvoice_updatesHourlyRateAndRecalculates() {
        InvoiceUpdateDto dto = new InvoiceUpdateDto();
        dto.setHourlyRate(75.0);
        dto.setExtraCosts(null);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponseDto result = invoiceService.updateInvoice(1L, dto);

        assertThat(result.getHourlyRate()).isEqualTo(75.0);
        // totalAmount = 8 * 75 + 100 = 700
        assertThat(result.getTotalAmount()).isEqualTo(700.0);
    }

    @Test
    void updateInvoice_updatesExtraCostsAndRecalculates() {
        InvoiceUpdateDto dto = new InvoiceUpdateDto();
        dto.setHourlyRate(null);
        dto.setExtraCosts(50.0);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponseDto result = invoiceService.updateInvoice(1L, dto);

        assertThat(result.getExtraCosts()).isEqualTo(50.0);
        // totalAmount = 8 * 50 + 50 = 450
        assertThat(result.getTotalAmount()).isEqualTo(450.0);
    }

    @Test
    void updateInvoice_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.updateInvoice(99L, new InvoiceUpdateDto()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ── updateInvoiceStatus ───────────────────────────────────────────────────

    @Test
    void updateInvoiceStatus_setsApprovedStatus() {
        InvoiceStatusUpdateDto dto = new InvoiceStatusUpdateDto();
        dto.setStatus("APPROVED");
        dto.setClientComment("Looks good");

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponseDto result = invoiceService.updateInvoiceStatus(1L, dto);

        assertThat(result.getStatus()).isEqualTo("APPROVED");
        assertThat(result.getClientComment()).isEqualTo("Looks good");
    }

    @Test
    void updateInvoiceStatus_setsRejectedStatusWithComment() {
        InvoiceStatusUpdateDto dto = new InvoiceStatusUpdateDto();
        dto.setStatus("rejected");   // lowercase → service uppercases
        dto.setClientComment("Not acceptable");

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponseDto result = invoiceService.updateInvoiceStatus(1L, dto);

        assertThat(result.getStatus()).isEqualTo("REJECTED");
        assertThat(result.getClientComment()).isEqualTo("Not acceptable");
    }

    @Test
    void updateInvoiceStatus_throwsDuplicateResourceExceptionForInvalidStatus() {
        InvoiceStatusUpdateDto dto = new InvoiceStatusUpdateDto();
        dto.setStatus("INVALID");

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));

        assertThatThrownBy(() -> invoiceService.updateInvoiceStatus(1L, dto))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("Invalid status");
    }

    @Test
    void updateInvoiceStatus_throwsResourceNotFoundWhenMissing() {
        InvoiceStatusUpdateDto dto = new InvoiceStatusUpdateDto();
        dto.setStatus("APPROVED");

        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.updateInvoiceStatus(99L, dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void updateInvoiceStatus_preservesExistingCommentWhenNewCommentIsNull() {
        invoice.setClientComment("Original comment");

        InvoiceStatusUpdateDto dto = new InvoiceStatusUpdateDto();
        dto.setStatus("PENDING");
        dto.setClientComment(null);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponseDto result = invoiceService.updateInvoiceStatus(1L, dto);

        assertThat(result.getClientComment()).isEqualTo("Original comment");
    }

    // ── deleteInvoice ─────────────────────────────────────────────────────────

    @Test
    void deleteInvoice_deletesSuccessfully() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);

        invoiceService.deleteInvoice(1L);

        verify(invoiceRepository).deleteById(1L);
    }

    @Test
    void deleteInvoice_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> invoiceService.deleteInvoice(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(invoiceRepository, never()).deleteById(any());
    }

    // ── recalculateInvoiceTotals ──────────────────────────────────────────────

    @Test
    void recalculateInvoiceTotals_sumsTimeEntryHoursAndRecalculatesAmount() {
        TimeEntry entry1 = new TimeEntry();
        entry1.setHours(3.0);

        TimeEntry entry2 = new TimeEntry();
        entry2.setHours(5.0);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(timeEntryRepository.findByInvoiceId(1L)).thenReturn(List.of(entry1, entry2));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        invoiceService.recalculateInvoiceTotals(1L);

        // totalHours = 8.0, rate = 50.0, extra = 100.0 → total = 500.0
        verify(invoiceRepository).save(argThat(saved ->
                saved.getTotalHours().equals(8.0) &&
                        saved.getTotalAmount().equals(500.0)
        ));
    }

    @Test
    void recalculateInvoiceTotals_zeroTotalWhenNoTimeEntries() {
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(timeEntryRepository.findByInvoiceId(1L)).thenReturn(List.of());
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        invoiceService.recalculateInvoiceTotals(1L);

        // totalHours = 0, rate = 50, extra = 100 → total = 100
        verify(invoiceRepository).save(argThat(saved ->
                saved.getTotalHours().equals(0.0) &&
                        saved.getTotalAmount().equals(100.0)
        ));
    }

    @Test
    void recalculateInvoiceTotals_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.recalculateInvoiceTotals(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }
}