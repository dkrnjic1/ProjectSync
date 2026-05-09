package ba.etf.nwt.billingservice.service;

import ba.etf.nwt.billingservice.dto.InvoiceCreateDto;
import ba.etf.nwt.billingservice.dto.InvoiceResponseDto;
import ba.etf.nwt.billingservice.dto.InvoiceStatusUpdateDto;
import ba.etf.nwt.billingservice.dto.InvoiceUpdateDto;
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
class InvoiceServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private TimeEntryRepository timeEntryRepository;

    @InjectMocks
    private InvoiceService invoiceService;

    private Invoice invoice;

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
        invoice.setStatus(InvoiceStatus.SENT);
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
        assertThat(result.get(0).getStatus()).isEqualTo(InvoiceStatus.SENT);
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

        assertThat(result.getStatus()).isEqualTo(InvoiceStatus.SENT);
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
    void updateInvoiceStatus_setsPaidStatus() {
        InvoiceStatusUpdateDto dto = new InvoiceStatusUpdateDto();
        dto.setStatus(InvoiceStatus.PAID);
        dto.setClientComment("Invoice has been fully paid.");

        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        InvoiceResponseDto result = invoiceService.updateInvoiceStatus(1L, dto);

        assertThat(result.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(result.getClientComment()).isEqualTo("Invoice has been fully paid.");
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
        when(timeEntryRepository.findByInvoice_InvoiceId(1L)).thenReturn(List.of(entry1, entry2));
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
        when(timeEntryRepository.findByInvoice_InvoiceId(1L)).thenReturn(List.of());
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

    // Pagination & sorting ───────────────────────────────────

    @Test
    void getInvoicesPaginated_returnsPageOfDtos() {
        Page<Invoice> page = new PageImpl<>(List.of(invoice), PageRequest.of(0, 10), 1);
        when(invoiceRepository.findAllPaginated(any(Pageable.class))).thenReturn(page);

        Page<InvoiceResponseDto> result = invoiceService.getInvoicesPaginated(
                0, 10, "issueDate", Sort.Direction.DESC);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getInvoiceId()).isEqualTo(1L);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    void getInvoicesPaginated_appliesCorrectSortDirectionAndField() {
        Page<Invoice> page = new PageImpl<>(List.of());
        when(invoiceRepository.findAllPaginated(any(Pageable.class))).thenReturn(page);

        invoiceService.getInvoicesPaginated(0, 10, "totalAmount", Sort.Direction.ASC);

        verify(invoiceRepository).findAllPaginated(argThat(pageable -> {
            Sort.Order order = pageable.getSort().getOrderFor("totalAmount");
            return order != null && order.getDirection() == Sort.Direction.ASC;
        }));
    }

    @Test
    void getInvoicesPaginated_respectsPageAndSizeParams() {
        Page<Invoice> page = new PageImpl<>(List.of());
        when(invoiceRepository.findAllPaginated(any(Pageable.class))).thenReturn(page);

        invoiceService.getInvoicesPaginated(2, 5, "issueDate", Sort.Direction.DESC);

        verify(invoiceRepository).findAllPaginated(argThat(p ->
                p.getPageNumber() == 2 && p.getPageSize() == 5));
    }

    @Test
    void getInvoicesByProjectPaginated_filtersCorrectly() {
        Page<Invoice> page = new PageImpl<>(List.of(invoice), PageRequest.of(0, 10), 1);
        when(invoiceRepository.findByProjectIdPaginated(eq(10L), any(Pageable.class))).thenReturn(page);

        Page<InvoiceResponseDto> result = invoiceService.getInvoicesByProjectPaginated(
                10L, 0, 10, "issueDate", Sort.Direction.DESC);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getProjectId()).isEqualTo(10L);
        verify(invoiceRepository).findByProjectIdPaginated(eq(10L), any(Pageable.class));
    }

    @Test
    void getInvoicesByStatusPaginated_returnsPageForValidStatus() {
        Page<Invoice> page = new PageImpl<>(List.of(invoice), PageRequest.of(0, 10), 1);
        when(invoiceRepository.findByStatusPaginated(eq(InvoiceStatus.SENT), any(Pageable.class)))
                .thenReturn(page);

        Page<InvoiceResponseDto> result = invoiceService.getInvoicesByStatusPaginated(InvoiceStatus.SENT, 0, 10);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getStatus()).isEqualTo(InvoiceStatus.SENT);
    }

    // PATCH — JSON Merge Patch ───────────────────────────────

    @Test
    void patchInvoice_updatesOnlyHourlyRateAndRecalculates() {
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        InvoiceResponseDto result = invoiceService.patchInvoice(1L, Map.of("hourlyRate", 75.0));

        assertThat(result.getHourlyRate()).isEqualTo(75.0);
        assertThat(result.getExtraCosts()).isEqualTo(100.0);        // unchanged
        assertThat(result.getTotalAmount()).isEqualTo(8 * 75 + 100); // recalculated = 700
    }

    @Test
    void patchInvoice_updatesOnlyExtraCostsAndRecalculates() {
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        InvoiceResponseDto result = invoiceService.patchInvoice(1L, Map.of("extraCosts", 50.0));

        assertThat(result.getExtraCosts()).isEqualTo(50.0);
        assertThat(result.getHourlyRate()).isEqualTo(50.0);         // unchanged
        assertThat(result.getTotalAmount()).isEqualTo(8 * 50 + 50);  // recalculated = 450
    }

    @Test
    void patchInvoice_setsClientCommentToNull() {
        invoice.setClientComment("Old comment");
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        Map<String, Object> patch = new HashMap<>();
        patch.put("clientComment", null);
        InvoiceResponseDto result = invoiceService.patchInvoice(1L, patch);

        assertThat(result.getClientComment()).isNull();
    }

    @Test
    void patchInvoice_appliesMultipleFieldsSimultaneously() {
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        InvoiceResponseDto result = invoiceService.patchInvoice(1L,
                Map.of("hourlyRate", 60.0, "extraCosts", 200.0));

        assertThat(result.getHourlyRate()).isEqualTo(60.0);
        assertThat(result.getExtraCosts()).isEqualTo(200.0);
        assertThat(result.getTotalAmount()).isEqualTo(8 * 60 + 200); // 680
    }

    @Test
    void patchInvoice_throwsWhenHourlyRateIsExplicitlyNull() {
        when(invoiceRepository.findById(1L)).thenReturn(Optional.of(invoice));
        Map<String, Object> patch = new HashMap<>();
        patch.put("hourlyRate", null);

        assertThatThrownBy(() -> invoiceService.patchInvoice(1L, patch))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hourlyRate");
    }

    @Test
    void patchInvoice_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.patchInvoice(99L, Map.of("hourlyRate", 50.0)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    // Batch create ───────────────────────────────────────────

    @Test
    void createInvoicesBatch_savesAllAndReturnsDtos() {
        InvoiceCreateDto dto1 = makeCreateDto(10L, 50.0, 100.0);
        InvoiceCreateDto dto2 = makeCreateDto(20L, 80.0, 0.0);

        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> {
            Invoice saved = inv.getArgument(0);
            saved.setInvoiceId(saved.getInvoiceId() == null ? 1L : saved.getInvoiceId());
            return saved;
        });

        List<InvoiceResponseDto> result = invoiceService.createInvoicesBatch(List.of(dto1, dto2));

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
        assertThat(result.get(1).getProjectId()).isEqualTo(20L);
        verify(invoiceRepository, times(2)).save(any(Invoice.class));
    }

    @Test
    void createInvoicesBatch_eachInvoiceStartsAsSentWithZeroHours() {
        InvoiceCreateDto dto = makeCreateDto(10L, 50.0, 100.0);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        List<InvoiceResponseDto> result = invoiceService.createInvoicesBatch(List.of(dto));

        assertThat(result.get(0).getStatus()).isEqualTo(InvoiceStatus.SENT);
        assertThat(result.get(0).getTotalHours()).isEqualTo(0.0);
        assertThat(result.get(0).getClientComment()).isNull();
    }

    @Test
    void createInvoicesBatch_calculatesTotalAmountCorrectlyForEach() {
        InvoiceCreateDto dto = makeCreateDto(10L, 100.0, 250.0);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(i -> i.getArgument(0));

        List<InvoiceResponseDto> result = invoiceService.createInvoicesBatch(List.of(dto));

        // totalHours=0, rate=100, extra=250 → total=250
        assertThat(result.get(0).getTotalAmount()).isEqualTo(250.0);
    }

    @Test
    void createInvoicesBatch_throwsOnNegativeHourlyRate() {
        InvoiceCreateDto invalid = makeCreateDto(10L, -5.0, 0.0);

        assertThatThrownBy(() -> invoiceService.createInvoicesBatch(List.of(invalid)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("hourly rate");
    }

    @Test
    void createInvoicesBatch_throwsOnMissingProjectId() {
        InvoiceCreateDto invalid = makeCreateDto(null, 50.0, 0.0);

        assertThatThrownBy(() -> invoiceService.createInvoicesBatch(List.of(invalid)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("projectId");
    }

    @Test
    void createInvoicesBatch_throwsOnEmptyList() {
        assertThatThrownBy(() -> invoiceService.createInvoicesBatch(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // Entity graph ───────────────────────────────────────────

    @Test
    void getInvoiceWithTimeEntries_returnsDto() {
        when(invoiceRepository.findByIdWithTimeEntries(1L)).thenReturn(Optional.of(invoice));

        InvoiceResponseDto result = invoiceService.getInvoiceWithTimeEntries(1L);

        assertThat(result.getInvoiceId()).isEqualTo(1L);
        verify(invoiceRepository).findByIdWithTimeEntries(1L);
        // Must NOT use the plain findById path
        verify(invoiceRepository, never()).findById(any());
    }

    @Test
    void getInvoiceWithTimeEntries_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.findByIdWithTimeEntries(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> invoiceService.getInvoiceWithTimeEntries(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void getInvoicesByProjectWithTimeEntries_returnsListOfDtos() {
        when(invoiceRepository.findByProjectIdWithTimeEntries(10L)).thenReturn(List.of(invoice));

        List<InvoiceResponseDto> result = invoiceService.getInvoicesByProjectWithTimeEntries(10L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(10L);
        verify(invoiceRepository).findByProjectIdWithTimeEntries(10L);
    }

    // ── NON-TRIVIAL 5: Transactional delete with time entries ─────────────────

    @Test
    void deleteInvoiceWithTimeEntries_deletesEntriesThenInvoice() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(timeEntryRepository.deleteAllByInvoiceId(1L)).thenReturn(3);
        doNothing().when(invoiceRepository).deleteById(1L);

        invoiceService.deleteInvoiceWithTimeEntries(1L);

        InOrder order = inOrder(timeEntryRepository, invoiceRepository);
        order.verify(timeEntryRepository).deleteAllByInvoiceId(1L);
        order.verify(invoiceRepository).deleteById(1L);
    }

    @Test
    void deleteInvoiceWithTimeEntries_throwsResourceNotFoundWhenMissing() {
        when(invoiceRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> invoiceService.deleteInvoiceWithTimeEntries(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");

        verify(timeEntryRepository, never()).deleteAllByInvoiceId(any());
        verify(invoiceRepository, never()).deleteById(any());
    }

    @Test
    void deleteInvoiceWithTimeEntries_succeedsWhenNoTimeEntries() {
        when(invoiceRepository.existsById(1L)).thenReturn(true);
        when(timeEntryRepository.deleteAllByInvoiceId(1L)).thenReturn(0);
        doNothing().when(invoiceRepository).deleteById(1L);

        invoiceService.deleteInvoiceWithTimeEntries(1L);

        verify(timeEntryRepository).deleteAllByInvoiceId(1L);
        verify(invoiceRepository).deleteById(1L);
    }

    // Bulk status update ────────────────────────────────────

    @Test
    void bulkUpdateProjectInvoiceStatus_returnsUpdatedCount() {
        when(invoiceRepository.bulkUpdateStatusForProject(10L, InvoiceStatus.SENT, InvoiceStatus.PAID))
                .thenReturn(3);

        int updated = invoiceService.bulkUpdateProjectInvoiceStatus(10L, InvoiceStatus.SENT, InvoiceStatus.PAID);

        assertThat(updated).isEqualTo(3);
        verify(invoiceRepository).bulkUpdateStatusForProject(10L, InvoiceStatus.SENT, InvoiceStatus.PAID);
    }

    @Test
    void bulkUpdateProjectInvoiceStatus_returnsZeroWhenNoMatchingInvoices() {
        when(invoiceRepository.bulkUpdateStatusForProject(10L, InvoiceStatus.CANCELLED, InvoiceStatus.PAID))
                .thenReturn(0);

        assertThat(invoiceService.bulkUpdateProjectInvoiceStatus(10L, InvoiceStatus.CANCELLED, InvoiceStatus.PAID))
                .isZero();
    }

    // Custom JPQL filters ───────────────────────────────────

    @Test
    void getInvoicesByStatus_returnsMatchingList() {
        when(invoiceRepository.findByStatus(InvoiceStatus.SENT)).thenReturn(List.of(invoice));

        List<InvoiceResponseDto> result = invoiceService.getInvoicesByStatus(InvoiceStatus.SENT);

        assertThat(result).hasSize(1);
        verify(invoiceRepository).findByStatus(InvoiceStatus.SENT);
    }

    /*@Test
    void getInvoicesByDateRange_returnsMatchingList() {
        Date from = new Date(0L);
        Date to   = new Date();
        when(invoiceRepository.findByIssueDateBetween(from, to)).thenReturn(List.of(invoice));

        List<InvoiceResponseDto> result = invoiceService.getInvoicesByDateRange(from, to);

        assertThat(result).hasSize(1);
        verify(invoiceRepository).findByIssueDateBetween(from, to);
    }*/

    /*@Test
    void getInvoicesByDateRange_throwsWhenFromIsAfterTo() {
        Date from = new Date();
        Date to   = new Date(0L);

        assertThatThrownBy(() -> invoiceService.getInvoicesByDateRange(from, to))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("from");
    }

    @Test
    void getInvoicesByDateRange_throwsWhenEitherDateIsNull() {
        assertThatThrownBy(() -> invoiceService.getInvoicesByDateRange(null, new Date()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> invoiceService.getInvoicesByDateRange(new Date(), null))
                .isInstanceOf(IllegalArgumentException.class);
    }*/

    @Test
    void getInvoicesAboveAmount_returnsMatchingList() {
        when(invoiceRepository.findByTotalAmountGreaterThanEqual(400.0))
                .thenReturn(List.of(invoice));

        List<InvoiceResponseDto> result = invoiceService.getInvoicesAboveAmount(400.0);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getTotalAmount()).isGreaterThanOrEqualTo(400.0);
        verify(invoiceRepository).findByTotalAmountGreaterThanEqual(400.0);
    }

    @Test
    void getInvoicesAboveAmount_throwsOnNegativeAmount() {
        assertThatThrownBy(() -> invoiceService.getInvoicesAboveAmount(-1.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("non-negative");
    }

    // ── NON-TRIVIAL 8: Revenue summary ───────────────────────────────────────

    @Test
    void getRevenueSummaryPerProject_returnsCorrectMap() {
        when(invoiceRepository.getRevenueSummaryPerProject()).thenReturn(
                List.of(new Object[]{10L, 1500.0, 3L},
                        new Object[]{20L, 800.0,  2L}));

        Map<Long, Map<String, Object>> result = invoiceService.getRevenueSummaryPerProject();

        assertThat(result).containsKey(10L).containsKey(20L);
        assertThat(result.get(10L)).containsEntry("totalRevenue", 1500.0)
                .containsEntry("invoiceCount", 3L);
        assertThat(result.get(20L)).containsEntry("totalRevenue", 800.0)
                .containsEntry("invoiceCount", 2L);
    }

    @Test
    void getRevenueSummaryPerProject_returnsEmptyMapWhenNoInvoices() {
        when(invoiceRepository.getRevenueSummaryPerProject()).thenReturn(List.of());

        assertThat(invoiceService.getRevenueSummaryPerProject()).isEmpty();
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private InvoiceCreateDto makeCreateDto(Long projectId, Double hourlyRate, Double extraCosts) {
        InvoiceCreateDto dto = new InvoiceCreateDto();
        dto.setProjectId(projectId);
        dto.setIssueDate(new Date());
        dto.setHourlyRate(hourlyRate);
        dto.setExtraCosts(extraCosts);
        return dto;
    }

}