package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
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
class TimeEntryServiceTest {

    @Mock
    private TimeEntryRepository timeEntryRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private InvoiceService invoiceService;

    @InjectMocks
    private TimeEntryService timeEntryService;

    private TimeEntry timeEntry;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        invoice = new Invoice();
        invoice.setInvoiceId(1L);
        invoice.setProjectId(10L);
        invoice.setIssueDate(new Date());
        invoice.setTotalHours(0.0);
        invoice.setHourlyRate(50.0);
        invoice.setExtraCosts(100.0);
        invoice.setTotalAmount(100.0);
        invoice.setStatus("PENDING");

        timeEntry = new TimeEntry();
        timeEntry.setTimeEntryId(1L);
        timeEntry.setProjectId(10L);
        timeEntry.setUserId(5L);
        timeEntry.setInvoiceId(1L);
        timeEntry.setHours(4.0);
        timeEntry.setDescription("Backend development");
        timeEntry.setWorkDate(new Date());
    }

    // ── getAllTimeEntries ─────────────────────────────────────────────────────

    @Test
    void getAllTimeEntries_returnsAllAsDtos() {
        when(timeEntryRepository.findAll()).thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.getAllTimeEntries();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTimeEntryId()).isEqualTo(1L);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
        assertThat(result.get(0).getUserId()).isEqualTo(5L);
        assertThat(result.get(0).getInvoiceId()).isEqualTo(1L);
        assertThat(result.get(0).getHours()).isEqualTo(4.0);
        assertThat(result.get(0).getDescription()).isEqualTo("Backend development");
    }

    @Test
    void getAllTimeEntries_returnsEmptyListWhenNone() {
        when(timeEntryRepository.findAll()).thenReturn(List.of());

        assertThat(timeEntryService.getAllTimeEntries()).isEmpty();
    }

    // ── getTimeEntryById ──────────────────────────────────────────────────────

    @Test
    void getTimeEntryById_returnsDtoWhenFound() {
        when(timeEntryRepository.findById(1L)).thenReturn(Optional.of(timeEntry));

        TimeEntryResponseDto result = timeEntryService.getTimeEntryById(1L);

        assertThat(result.getTimeEntryId()).isEqualTo(1L);
        assertThat(result.getHours()).isEqualTo(4.0);
        assertThat(result.getUserId()).isEqualTo(5L);
    }

    @Test
    void getTimeEntryById_throwsResourceNotFoundWhenMissing() {
        when(timeEntryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timeEntryService.getTimeEntryById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // ── getTimeEntriesByProjectId ─────────────────────────────────────────────

    @Test
    void getTimeEntriesByProjectId_returnsMatchingEntries() {
        when(timeEntryRepository.findByProjectId(10L)).thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByProjectId(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
    }

    @Test
    void getTimeEntriesByProjectId_returnsEmptyWhenNoMatch() {
        when(timeEntryRepository.findByProjectId(999L)).thenReturn(List.of());

        assertThat(timeEntryService.getTimeEntriesByProjectId(999L)).isEmpty();
    }

    // ── getTimeEntriesByInvoiceId ─────────────────────────────────────────────

    @Test
    void getTimeEntriesByInvoiceId_returnsMatchingEntries() {
        when(timeEntryRepository.findByInvoiceId(1L)).thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByInvoiceId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInvoiceId()).isEqualTo(1L);
    }

    @Test
    void getTimeEntriesByInvoiceId_returnsEmptyWhenNone() {
        when(timeEntryRepository.findByInvoiceId(999L)).thenReturn(List.of());

        assertThat(timeEntryService.getTimeEntriesByInvoiceId(999L)).isEmpty();
    }

    // ── createTimeEntry ───────────────────────────────────────────────────────

    @Test
    void createTimeEntry_savesEntryAndTriggersRecalculation() {
        TimeEntryCreateDto dto = new TimeEntryCreateDto();
        dto.setProjectId(10L);
        dto.setUserId(5L);
        dto.setInvoiceId(1L);
        dto.setHours(3.0);
        dto.setDescription("Frontend development");
        dto.setWorkDate(new Date());

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(timeEntryRepository.save(any(TimeEntry.class))).thenAnswer(inv -> {
            TimeEntry saved = inv.getArgument(0);
            saved.setTimeEntryId(2L);
            return saved;
        });
        doNothing().when(invoiceService).recalculateInvoiceTotals(1L);

        TimeEntryResponseDto result = timeEntryService.createTimeEntry(dto);

        assertThat(result.getProjectId()).isEqualTo(10L);
        assertThat(result.getUserId()).isEqualTo(5L);
        assertThat(result.getInvoiceId()).isEqualTo(1L);
        assertThat(result.getHours()).isEqualTo(3.0);
        assertThat(result.getDescription()).isEqualTo("Frontend development");
        verify(timeEntryRepository).save(any(TimeEntry.class));
        verify(invoiceService).recalculateInvoiceTotals(1L);
    }

    @Test
    void createTimeEntry_throwsResourceNotFoundWhenInvoiceMissing() {
        TimeEntryCreateDto dto = new TimeEntryCreateDto();
        dto.setProjectId(10L);
        dto.setUserId(5L);
        dto.setInvoiceId(99L);
        dto.setHours(2.0);
        dto.setWorkDate(new Date());

        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timeEntryService.createTimeEntry(dto))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(timeEntryRepository, never()).save(any());
        verify(invoiceService, never()).recalculateInvoiceTotals(any());
    }

    @Test
    void createTimeEntry_mapsAllDtoFieldsOntoSavedEntity() {
        Date workDate = new Date();

        TimeEntryCreateDto dto = new TimeEntryCreateDto();
        dto.setProjectId(10L);
        dto.setUserId(5L);
        dto.setInvoiceId(1L);
        dto.setHours(8.0);
        dto.setDescription("Full day session");
        dto.setWorkDate(workDate);

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(timeEntryRepository.save(any(TimeEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(invoiceService).recalculateInvoiceTotals(1L);

        timeEntryService.createTimeEntry(dto);

        verify(timeEntryRepository).save(argThat(saved ->
                saved.getProjectId().equals(10L)        &&
                        saved.getUserId().equals(5L)            &&
                        saved.getInvoiceId().equals(1L)         &&
                        saved.getHours().equals(8.0)            &&
                        saved.getDescription().equals("Full day session") &&
                        saved.getWorkDate().equals(workDate)
        ));
    }

    // ── updateTimeEntry ───────────────────────────────────────────────────────

    @Test
    void updateTimeEntry_updatesHoursAndDescriptionThenRecalculates() {
        TimeEntryUpdateDto dto = new TimeEntryUpdateDto();
        dto.setHours(6.0);
        dto.setDescription("Updated description");

        when(timeEntryRepository.findById(1L)).thenReturn(Optional.of(timeEntry));
        when(timeEntryRepository.save(any(TimeEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(invoiceService).recalculateInvoiceTotals(1L);

        TimeEntryResponseDto result = timeEntryService.updateTimeEntry(1L, dto);

        assertThat(result.getHours()).isEqualTo(6.0);
        assertThat(result.getDescription()).isEqualTo("Updated description");
        verify(invoiceService).recalculateInvoiceTotals(1L);
    }

    @Test
    void updateTimeEntry_updatesOnlyHoursWhenDescriptionIsNull() {
        TimeEntryUpdateDto dto = new TimeEntryUpdateDto();
        dto.setHours(7.5);
        dto.setDescription(null);

        when(timeEntryRepository.findById(1L)).thenReturn(Optional.of(timeEntry));
        when(timeEntryRepository.save(any(TimeEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(invoiceService).recalculateInvoiceTotals(1L);

        TimeEntryResponseDto result = timeEntryService.updateTimeEntry(1L, dto);

        assertThat(result.getHours()).isEqualTo(7.5);
        assertThat(result.getDescription()).isEqualTo("Backend development"); // original preserved
        verify(invoiceService).recalculateInvoiceTotals(1L);
    }

    @Test
    void updateTimeEntry_updatesOnlyDescriptionWhenHoursIsNull() {
        TimeEntryUpdateDto dto = new TimeEntryUpdateDto();
        dto.setHours(null);
        dto.setDescription("Changed description");

        when(timeEntryRepository.findById(1L)).thenReturn(Optional.of(timeEntry));
        when(timeEntryRepository.save(any(TimeEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        doNothing().when(invoiceService).recalculateInvoiceTotals(1L);

        TimeEntryResponseDto result = timeEntryService.updateTimeEntry(1L, dto);

        assertThat(result.getHours()).isEqualTo(4.0);  // original preserved
        assertThat(result.getDescription()).isEqualTo("Changed description");
        verify(invoiceService).recalculateInvoiceTotals(1L);
    }

    @Test
    void updateTimeEntry_throwsResourceNotFoundWhenMissing() {
        when(timeEntryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timeEntryService.updateTimeEntry(99L, new TimeEntryUpdateDto()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(timeEntryRepository, never()).save(any());
        verify(invoiceService, never()).recalculateInvoiceTotals(any());
    }

    // ── deleteTimeEntry ───────────────────────────────────────────────────────

    @Test
    void deleteTimeEntry_deletesEntryThenRecalculatesParentInvoice() {
        when(timeEntryRepository.findById(1L)).thenReturn(Optional.of(timeEntry));
        doNothing().when(timeEntryRepository).deleteById(1L);
        doNothing().when(invoiceService).recalculateInvoiceTotals(1L);

        timeEntryService.deleteTimeEntry(1L);

        // delete must occur before recalculation — order matters
        InOrder order = inOrder(timeEntryRepository, invoiceService);
        order.verify(timeEntryRepository).deleteById(1L);
        order.verify(invoiceService).recalculateInvoiceTotals(1L);
    }

    @Test
    void deleteTimeEntry_recalculatesInvoiceIdStoredOnEntry() {
        // entry belongs to invoice 7, not 1 — verify correct invoiceId is used
        timeEntry.setInvoiceId(7L);

        when(timeEntryRepository.findById(1L)).thenReturn(Optional.of(timeEntry));
        doNothing().when(timeEntryRepository).deleteById(1L);
        doNothing().when(invoiceService).recalculateInvoiceTotals(7L);

        timeEntryService.deleteTimeEntry(1L);

        verify(invoiceService).recalculateInvoiceTotals(7L);
        verify(invoiceService, never()).recalculateInvoiceTotals(1L);
    }

    @Test
    void deleteTimeEntry_throwsResourceNotFoundWhenMissing() {
        when(timeEntryRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> timeEntryService.deleteTimeEntry(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(timeEntryRepository, never()).deleteById(any());
        verify(invoiceService, never()).recalculateInvoiceTotals(any());
    }
}