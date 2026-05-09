package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import static org.mockito.ArgumentMatchers.any;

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
        invoice.setStatus(InvoiceStatus.SENT);

        timeEntry = new TimeEntry();
        timeEntry.setTimeEntryId(1L);
        timeEntry.setProjectId(10L);
        timeEntry.setUserId(5L);
        timeEntry.setInvoice(invoice);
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
        when(timeEntryRepository.findByInvoice_InvoiceId(1L)).thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByInvoiceId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInvoiceId()).isEqualTo(1L);
    }

    @Test
    void getTimeEntriesByInvoiceId_returnsEmptyWhenNone() {
        when(timeEntryRepository.findByInvoice_InvoiceId(999L)).thenReturn(List.of());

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
                        saved.getInvoice().getInvoiceId().equals(1L)         &&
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
        timeEntry.getInvoice().setInvoiceId(7L);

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

    // Pagination & sorting ───────────────────────────────────

    @Test
    void getTimeEntriesByInvoicePaginated_returnsPageOfDtos() {
        Page<TimeEntry> page = new PageImpl<>(List.of(timeEntry), PageRequest.of(0, 10), 1);
        when(timeEntryRepository.findByInvoiceIdPaginated(eq(1L), any(Pageable.class)))
                .thenReturn(page);

        Page<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByInvoicePaginated(
                1L, 0, 10, "workDate", Sort.Direction.DESC);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getInvoiceId()).isEqualTo(1L);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getTimeEntriesByInvoicePaginated_appliesCorrectSortAndDirection() {
        Page<TimeEntry> page = new PageImpl<>(List.of());
        when(timeEntryRepository.findByInvoiceIdPaginated(eq(1L), any(Pageable.class)))
                .thenReturn(page);

        timeEntryService.getTimeEntriesByInvoicePaginated(1L, 0, 10, "hours", Sort.Direction.ASC);

        verify(timeEntryRepository).findByInvoiceIdPaginated(eq(1L), argThat(p -> {
            Sort.Order order = p.getSort().getOrderFor("hours");
            return order != null && order.getDirection() == Sort.Direction.ASC;
        }));
    }

    @Test
    void getTimeEntriesByInvoicePaginated_returnsEmptyPageWhenNoEntries() {
        Page<TimeEntry> empty = new PageImpl<>(List.of());
        when(timeEntryRepository.findByInvoiceIdPaginated(eq(99L), any(Pageable.class)))
                .thenReturn(empty);

        Page<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByInvoicePaginated(
                99L, 0, 10, "workDate", Sort.Direction.DESC);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
    }

    @Test
    void getTimeEntriesByUserPaginated_returnsPageForUser() {
        Page<TimeEntry> page = new PageImpl<>(List.of(timeEntry), PageRequest.of(0, 10), 1);
        when(timeEntryRepository.findByUserIdPaginated(eq(5L), any(Pageable.class)))
                .thenReturn(page);

        Page<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByUserPaginated(
                5L, 0, 10, "workDate", Sort.Direction.DESC);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getUserId()).isEqualTo(5L);
        verify(timeEntryRepository).findByUserIdPaginated(eq(5L), any(Pageable.class));
    }

    // Batch create ───────────────────────────────────────────

    @Test
    void createTimeEntriesBatch_savesAllEntriesAndRecalculatesOnce() {

        TimeEntryCreateDto dto1 =
                makeDto(10L, 5L, 1L, 3.0, "Frontend");

        TimeEntryCreateDto dto2 =
                makeDto(10L, 5L, 1L, 5.0, "Backend");

        Invoice invoice = new Invoice();
        invoice.setInvoiceId(1L);

        when(invoiceRepository.findAllById(anySet()))
                .thenReturn(List.of(invoice));

        when(timeEntryRepository.save(any(TimeEntry.class)))
                .thenAnswer(i -> i.getArgument(0));

        doNothing().when(invoiceService)
                .recalculateInvoiceTotals(1L);

        List<TimeEntryResponseDto> result =
                timeEntryService.createTimeEntriesBatch(List.of(dto1, dto2));

        assertThat(result).hasSize(2);

        verify(timeEntryRepository, times(2))
                .save(any(TimeEntry.class));

        // Both entries belong to same invoice → recalculate only once
        verify(invoiceService, times(1))
                .recalculateInvoiceTotals(1L);
    }

    @Test
    void createTimeEntriesBatch_mapsAllFieldsCorrectly() {

        Date workDate = new Date();

        TimeEntryCreateDto dto =
                makeDto(10L, 5L, 1L, 4.0, "Design work");

        dto.setWorkDate(workDate);

        when(invoiceRepository.findAllById(anySet()))
                .thenReturn(List.of(invoice));

        when(timeEntryRepository.save(any(TimeEntry.class)))
                .thenAnswer(i -> i.getArgument(0));

        doNothing().when(invoiceService)
                .recalculateInvoiceTotals(1L);

        timeEntryService.createTimeEntriesBatch(List.of(dto));

        verify(timeEntryRepository).save(argThat(saved ->
                saved.getProjectId().equals(10L) &&
                        saved.getUserId().equals(5L) &&
                        saved.getInvoice().getInvoiceId().equals(1L) &&
                        saved.getHours().equals(4.0) &&
                        saved.getDescription().equals("Design work") &&
                        saved.getWorkDate().equals(workDate)
        ));
    }
    @Test
    void createTimeEntriesBatch_throwsWhenInvoiceNotFound() {
        TimeEntryCreateDto dto = makeDto(10L, 5L, 99L, 3.0, "Work");

        assertThatThrownBy(() -> timeEntryService.createTimeEntriesBatch(List.of(dto)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("One or more invoices not found");

        verify(timeEntryRepository, never()).save(any());
        verify(invoiceService, never()).recalculateInvoiceTotals(any());
    }

    @Test
    void createTimeEntriesBatch_throwsOnNonPositiveHours() {
        TimeEntryCreateDto invalid = makeDto(10L, 5L, 1L, 0.0, "Work");

        assertThatThrownBy(() -> timeEntryService.createTimeEntriesBatch(List.of(invalid)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive hours");
    }

    @Test
    void createTimeEntriesBatch_throwsOnEmptyList() {
        assertThatThrownBy(() -> timeEntryService.createTimeEntriesBatch(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Date range filter ─────────────────────────────────────

    @Test
    void getTimeEntriesByDateRange_returnsMatchingEntries() {
        Date from = new Date(0L);
        Date to   = new Date();
        when(timeEntryRepository.findByInvoiceIdAndWorkDateBetween(1L, from, to))
                .thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByDateRange(1L, from, to);

        assertThat(result).hasSize(1);
        verify(timeEntryRepository).findByInvoiceIdAndWorkDateBetween(1L, from, to);
    }

    @Test
    void getTimeEntriesByDateRange_throwsWhenFromIsAfterTo() {
        Date from = new Date();
        Date to   = new Date(0L);

        assertThatThrownBy(() -> timeEntryService.getTimeEntriesByDateRange(1L, from, to))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("from");
    }

    @Test
    void getTimeEntriesByDateRange_throwsWhenEitherDateIsNull() {
        assertThatThrownBy(() -> timeEntryService.getTimeEntriesByDateRange(1L, null, new Date()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> timeEntryService.getTimeEntriesByDateRange(1L, new Date(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ── NON-TRIVIAL 4: Description keyword search ─────────────────────────────

    @Test
    void searchByDescription_returnsMatchingEntries() {
        when(timeEntryRepository.searchByDescription(1L, "backend")).thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.searchByDescription(1L, "backend");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDescription()).isEqualTo("Backend development");
        verify(timeEntryRepository).searchByDescription(1L, "backend");
    }

    @Test
    void searchByDescription_returnsEmptyListWhenNoMatch() {
        when(timeEntryRepository.searchByDescription(1L, "mobile")).thenReturn(List.of());

        assertThat(timeEntryService.searchByDescription(1L, "mobile")).isEmpty();
    }

    @Test
    void searchByDescription_throwsOnBlankKeyword() {
        assertThatThrownBy(() -> timeEntryService.searchByDescription(1L, "  "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("keyword");
    }

    @Test
    void searchByDescription_throwsOnNullKeyword() {
        assertThatThrownBy(() -> timeEntryService.searchByDescription(1L, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // User entries across all projects ───────────────────────

    @Test
    void getTimeEntriesByUser_returnsAllUserEntries() {
        when(timeEntryRepository.findByUserId(5L)).thenReturn(List.of(timeEntry));

        List<TimeEntryResponseDto> result = timeEntryService.getTimeEntriesByUser(5L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo(5L);
        verify(timeEntryRepository).findByUserId(5L);
    }

    @Test
    void getTimeEntriesByUser_returnsEmptyWhenNoEntries() {
        when(timeEntryRepository.findByUserId(99L)).thenReturn(List.of());

        assertThat(timeEntryService.getTimeEntriesByUser(99L)).isEmpty();
    }

    // Hours per user aggregate ───────────────────────────────

    @Test
    void getHoursPerUserForInvoice_returnsCorrectMap() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(timeEntryRepository.getTotalHoursPerUserForInvoice(1L)).thenReturn(
                List.of(new Object[]{5L, 12.0}, new Object[]{6L, 8.5}));

        Map<Long, Double> result = timeEntryService.getHoursPerUserForInvoice(1L);

        assertThat(result).containsEntry(5L, 12.0).containsEntry(6L, 8.5);
    }

    @Test
    void getHoursPerUserForInvoice_returnsEmptyMapWhenNoEntries() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(timeEntryRepository.getTotalHoursPerUserForInvoice(1L)).thenReturn(List.of());

        assertThat(timeEntryService.getHoursPerUserForInvoice(1L)).isEmpty();
    }

    @Test
    void getHoursPerUserForInvoice_throwsResourceNotFoundWhenInvoiceMissing() {
        when(invoiceRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> timeEntryService.getHoursPerUserForInvoice(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // Transactional reassign ────────────────────────────────

    /*@Test
    void reassignTimeEntriesToInvoice_movesEntriesAndRecalculatesBothInvoices() {
        TimeEntry second = new TimeEntry();
        second.setTimeEntryId(2L);
        second.setInvoiceId(1L);
        second.setHours(2.0);

        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(invoiceRepository.existsById(2L)).thenReturn(true);
        when(timeEntryRepository.findByInvoiceId(1L)).thenReturn(List.of(timeEntry, second));
        when(timeEntryRepository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));
        doNothing().when(invoiceService).recalculateInvoiceTotals(anyLong());

        int moved = timeEntryService.reassignTimeEntriesToInvoice(1L, 2L);

        assertThat(moved).isEqualTo(2);
        verify(timeEntryRepository).saveAll(argThat(entries ->
                ((List<TimeEntry>) entries).stream().allMatch(e -> e.getInvoiceId().equals(2L))));

        InOrder order = inOrder(timeEntryRepository, invoiceService);
        order.verify(timeEntryRepository).saveAll(anyList());
        order.verify(invoiceService).recalculateInvoiceTotals(1L);
        order.verify(invoiceService).recalculateInvoiceTotals(2L);
    }

    @Test
    void reassignTimeEntriesToInvoice_returnsZeroWhenSourceIsEmpty() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(invoiceRepository.existsById(2L)).thenReturn(true);
        when(timeEntryRepository.findByInvoiceId(1L)).thenReturn(List.of());

        int moved = timeEntryService.reassignTimeEntriesToInvoice(1L, 2L);

        assertThat(moved).isZero();
        verify(timeEntryRepository, never()).saveAll(anyList());
        verify(invoiceService, never()).recalculateInvoiceTotals(anyLong());
    }

    @Test
    void reassignTimeEntriesToInvoice_throwsWhenSourceInvoiceNotFound() {
        when(invoiceRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> timeEntryService.reassignTimeEntriesToInvoice(99L, 2L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(timeEntryRepository, never()).findByInvoiceId(any());
    }

    @Test
    void reassignTimeEntriesToInvoice_throwsWhenTargetInvoiceNotFound() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(invoiceRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> timeEntryService.reassignTimeEntriesToInvoice(1L, 99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(timeEntryRepository, never()).findByInvoiceId(any());
    }*/

    // ── Helper ────────────────────────────────────────────────────────────────

    private TimeEntryCreateDto makeDto(Long projectId, Long userId, Long invoiceId,
                                       Double hours, String description) {
        TimeEntryCreateDto dto = new TimeEntryCreateDto();
        dto.setProjectId(projectId);
        dto.setUserId(userId);
        dto.setInvoiceId(invoiceId);
        dto.setHours(hours);
        dto.setDescription(description);
        dto.setWorkDate(new Date());
        return dto;
    }

}