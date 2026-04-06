package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.InvoiceCreateDto;
import ba.etf.nwt.billingservice.dto.InvoiceResponseDto;
import ba.etf.nwt.billingservice.dto.InvoiceStatusUpdateDto;
import ba.etf.nwt.billingservice.dto.InvoiceUpdateDto;
import ba.etf.nwt.billingservice.exception.DuplicateResourceException;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.service.InvoiceService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(InvoiceController.class)
class InvoiceControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @MockitoBean
    private InvoiceService invoiceService;

    private InvoiceResponseDto responseDto;
    private InvoiceCreateDto createDto;

    @BeforeEach
    void setUp() {
        responseDto = new InvoiceResponseDto(
                1L,
                10L,
                new Date(),
                8.0,
                50.0,
                100.0,
                500.0,
                "PENDING",
                null
        );

        createDto = new InvoiceCreateDto();
        createDto.setProjectId(10L);
        createDto.setIssueDate(new Date());
        createDto.setHourlyRate(50.0);
        createDto.setExtraCosts(100.0);
    }

    // ── GET /api/invoices ─────────────────────────────────────────────────────

    @Test
    void getAllInvoices_returns200WithList() throws Exception {
        when(invoiceService.getAllInvoices()).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/invoices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invoiceId").value(1))
                .andExpect(jsonPath("$[0].projectId").value(10))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].totalAmount").value(500.0));
    }

    @Test
    void getAllInvoices_returns200WithEmptyList() throws Exception {
        when(invoiceService.getAllInvoices()).thenReturn(List.of());

        mockMvc.perform(get("/api/invoices"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/invoices/{id} ────────────────────────────────────────────────

    @Test
    void getInvoiceById_returns200WhenFound() throws Exception {
        when(invoiceService.getInvoiceById(1L)).thenReturn(responseDto);

        mockMvc.perform(get("/api/invoices/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invoiceId").value(1))
                .andExpect(jsonPath("$.hourlyRate").value(50.0))
                .andExpect(jsonPath("$.totalHours").value(8.0));
    }

    @Test
    void getInvoiceById_returns404WhenNotFound() throws Exception {
        when(invoiceService.getInvoiceById(99L))
                .thenThrow(new ResourceNotFoundException("Invoice with id 99 not found"));

        mockMvc.perform(get("/api/invoices/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/invoices/project/{projectId} ─────────────────────────────────

    @Test
    void getInvoicesByProject_returns200WithMatchingList() throws Exception {
        when(invoiceService.getInvoicesByProjectId(10L)).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/invoices/project/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectId").value(10));
    }

    @Test
    void getInvoicesByProject_returns200WithEmptyListWhenNone() throws Exception {
        when(invoiceService.getInvoicesByProjectId(999L)).thenReturn(List.of());

        mockMvc.perform(get("/api/invoices/project/999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── POST /api/invoices ────────────────────────────────────────────────────

    @Test
    void createInvoice_returns201WithCreatedInvoice() throws Exception {
        when(invoiceService.createInvoice(any(InvoiceCreateDto.class))).thenReturn(responseDto);

        mockMvc.perform(post("/api/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.invoiceId").value(1))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(500.0));
    }

    @Test
    void createInvoice_returns400WhenBodyIsMissing() throws Exception {
        mockMvc.perform(post("/api/invoices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // ── PUT /api/invoices/{id} ────────────────────────────────────────────────

    @Test
    void updateInvoice_returns200WithUpdatedInvoice() throws Exception {
        InvoiceUpdateDto updateDto = new InvoiceUpdateDto();
        updateDto.setHourlyRate(75.0);
        updateDto.setExtraCosts(200.0);

        InvoiceResponseDto updated = new InvoiceResponseDto(
                1L, 10L, new Date(), 8.0, 75.0, 200.0, 800.0, "PENDING", null
        );

        when(invoiceService.updateInvoice(eq(1L), any(InvoiceUpdateDto.class))).thenReturn(updated);

        mockMvc.perform(put("/api/invoices/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hourlyRate").value(75.0))
                .andExpect(jsonPath("$.totalAmount").value(800.0));
    }

    @Test
    void updateInvoice_returns404WhenNotFound() throws Exception {
        InvoiceUpdateDto updateDto = new InvoiceUpdateDto();
        updateDto.setHourlyRate(75.0);

        when(invoiceService.updateInvoice(eq(99L), any(InvoiceUpdateDto.class)))
                .thenThrow(new ResourceNotFoundException("Invoice with id 99 not found"));

        mockMvc.perform(put("/api/invoices/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isNotFound());
    }

    // ── PATCH /api/invoices/{id}/status ───────────────────────────────────────

    @Test
    void updateInvoiceStatus_returns200WithApprovedStatus() throws Exception {
        InvoiceStatusUpdateDto statusDto = new InvoiceStatusUpdateDto();
        statusDto.setStatus("APPROVED");
        statusDto.setClientComment("Looks good");

        InvoiceResponseDto approved = new InvoiceResponseDto(
                1L, 10L, new Date(), 8.0, 50.0, 100.0, 500.0, "APPROVED", "Looks good"
        );

        when(invoiceService.updateInvoiceStatus(eq(1L), any(InvoiceStatusUpdateDto.class)))
                .thenReturn(approved);

        mockMvc.perform(patch("/api/invoices/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.clientComment").value("Looks good"));
    }

    @Test
    void updateInvoiceStatus_returns200WithRejectedStatus() throws Exception {
        InvoiceStatusUpdateDto statusDto = new InvoiceStatusUpdateDto();
        statusDto.setStatus("REJECTED");
        statusDto.setClientComment("Not acceptable");

        InvoiceResponseDto rejected = new InvoiceResponseDto(
                1L, 10L, new Date(), 8.0, 50.0, 100.0, 500.0, "REJECTED", "Not acceptable"
        );

        when(invoiceService.updateInvoiceStatus(eq(1L), any(InvoiceStatusUpdateDto.class)))
                .thenReturn(rejected);

        mockMvc.perform(patch("/api/invoices/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.clientComment").value("Not acceptable"));
    }

    @Test
    void updateInvoiceStatus_returns400WhenStatusIsInvalid() throws Exception {
        InvoiceStatusUpdateDto statusDto = new InvoiceStatusUpdateDto();
        statusDto.setStatus("INVALID");

        when(invoiceService.updateInvoiceStatus(eq(1L), any(InvoiceStatusUpdateDto.class)))
                .thenThrow(new DuplicateResourceException("Invalid status. Allowed: PENDING, APPROVED, REJECTED"));

        mockMvc.perform(patch("/api/invoices/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusDto)))
                .andExpect(status().isConflict());
    }

    @Test
    void updateInvoiceStatus_returns404WhenNotFound() throws Exception {
        InvoiceStatusUpdateDto statusDto = new InvoiceStatusUpdateDto();
        statusDto.setStatus("APPROVED");

        when(invoiceService.updateInvoiceStatus(eq(99L), any(InvoiceStatusUpdateDto.class)))
                .thenThrow(new ResourceNotFoundException("Invoice with id 99 not found"));

        mockMvc.perform(patch("/api/invoices/99/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(statusDto)))
                .andExpect(status().isNotFound());
    }

    // ── DELETE /api/invoices/{id} ─────────────────────────────────────────────

    @Test
    void deleteInvoice_returns204WhenDeleted() throws Exception {
        doNothing().when(invoiceService).deleteInvoice(1L);

        mockMvc.perform(delete("/api/invoices/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteInvoice_returns404WhenNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("Invoice with id 99 not found"))
                .when(invoiceService).deleteInvoice(99L);

        mockMvc.perform(delete("/api/invoices/99"))
                .andExpect(status().isNotFound());
    }
}