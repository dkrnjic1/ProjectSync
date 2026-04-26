package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.exception.ResourceNotFoundException;
import ba.etf.nwt.billingservice.service.TimeEntryService;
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

@WebMvcTest(TimeEntryController.class)
class TimeEntryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule());

    @MockitoBean
    private TimeEntryService timeEntryService;

    private TimeEntryResponseDto responseDto;
    private TimeEntryCreateDto createDto;

    @BeforeEach
    void setUp() {
        // matches the exact fields from TimeEntryResponseDto constructor:
        // timeEntryId, projectId, userId, invoiceId, hours, description, workDate
        responseDto = new TimeEntryResponseDto(
                1L,
                10L,
                5L,
                1L,
                4.0,
                "Backend development",
                new Date()
        );

        createDto = new TimeEntryCreateDto();
        createDto.setProjectId(10L);
        createDto.setUserId(5L);
        createDto.setInvoiceId(1L);
        createDto.setHours(4.0);
        createDto.setDescription("Backend development");
        createDto.setWorkDate(new Date());
    }

    // ── GET /api/time-entries ─────────────────────────────────────────────────

    @Test
    void getAllTimeEntries_returns200WithList() throws Exception {
        when(timeEntryService.getAllTimeEntries()).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/time-entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].timeEntryId").value(1))
                .andExpect(jsonPath("$[0].projectId").value(10))
                .andExpect(jsonPath("$[0].userId").value(5))
                .andExpect(jsonPath("$[0].invoiceId").value(1))
                .andExpect(jsonPath("$[0].hours").value(4.0))
                .andExpect(jsonPath("$[0].description").value("Backend development"));
    }

    @Test
    void getAllTimeEntries_returns200WithEmptyList() throws Exception {
        when(timeEntryService.getAllTimeEntries()).thenReturn(List.of());

        mockMvc.perform(get("/api/time-entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/time-entries/{id} ────────────────────────────────────────────

    @Test
    void getTimeEntryById_returns200WhenFound() throws Exception {
        when(timeEntryService.getTimeEntryById(1L)).thenReturn(responseDto);

        mockMvc.perform(get("/api/time-entries/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timeEntryId").value(1))
                .andExpect(jsonPath("$.userId").value(5))
                .andExpect(jsonPath("$.hours").value(4.0));
    }

    @Test
    void getTimeEntryById_returns404WhenNotFound() throws Exception {
        when(timeEntryService.getTimeEntryById(99L))
                .thenThrow(new ResourceNotFoundException("TimeEntry with id 99 not found"));

        mockMvc.perform(get("/api/time-entries/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/time-entries/project/{projectId} ─────────────────────────────

    @Test
    void getTimeEntriesByProject_returns200WithMatchingList() throws Exception {
        when(timeEntryService.getTimeEntriesByProjectId(10L)).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/time-entries/project/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectId").value(10))
                .andExpect(jsonPath("$[0].userId").value(5));
    }

    @Test
    void getTimeEntriesByProject_returns200WithEmptyListWhenNone() throws Exception {
        when(timeEntryService.getTimeEntriesByProjectId(999L)).thenReturn(List.of());

        mockMvc.perform(get("/api/time-entries/project/999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── GET /api/time-entries/invoice/{invoiceId} ─────────────────────────────

    @Test
    void getTimeEntriesByInvoice_returns200WithMatchingList() throws Exception {
        when(timeEntryService.getTimeEntriesByInvoiceId(1L)).thenReturn(List.of(responseDto));

        mockMvc.perform(get("/api/time-entries/invoice/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invoiceId").value(1))
                .andExpect(jsonPath("$[0].description").value("Backend development"));
    }

    @Test
    void getTimeEntriesByInvoice_returns200WithEmptyListWhenNone() throws Exception {
        when(timeEntryService.getTimeEntriesByInvoiceId(999L)).thenReturn(List.of());

        mockMvc.perform(get("/api/time-entries/invoice/999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── POST /api/time-entries ────────────────────────────────────────────────

    @Test
    void createTimeEntry_returns201WithCreatedEntry() throws Exception {
        when(timeEntryService.createTimeEntry(any(TimeEntryCreateDto.class))).thenReturn(responseDto);

        mockMvc.perform(post("/api/time-entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.timeEntryId").value(1))
                .andExpect(jsonPath("$.projectId").value(10))
                .andExpect(jsonPath("$.userId").value(5))
                .andExpect(jsonPath("$.invoiceId").value(1))
                .andExpect(jsonPath("$.hours").value(4.0))
                .andExpect(jsonPath("$.description").value("Backend development"));
    }

    @Test
    void createTimeEntry_returns400WhenBodyIsMissing() throws Exception {
        mockMvc.perform(post("/api/time-entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTimeEntry_returns404WhenInvoiceDoesNotExist() throws Exception {
        createDto.setInvoiceId(99L);

        when(timeEntryService.createTimeEntry(any(TimeEntryCreateDto.class)))
                .thenThrow(new ResourceNotFoundException("Invoice with id 99 not found"));

        mockMvc.perform(post("/api/time-entries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createDto)))
                .andExpect(status().isNotFound());
    }

    // ── PUT /api/time-entries/{id} ────────────────────────────────────────────

    @Test
    void updateTimeEntry_returns200WithUpdatedEntry() throws Exception {
        TimeEntryUpdateDto updateDto = new TimeEntryUpdateDto();
        updateDto.setHours(6.0);
        updateDto.setDescription("Updated description");

        TimeEntryResponseDto updated = new TimeEntryResponseDto(
                1L, 10L, 5L, 1L, 6.0, "Updated description", new Date()
        );

        when(timeEntryService.updateTimeEntry(eq(1L), any(TimeEntryUpdateDto.class))).thenReturn(updated);

        mockMvc.perform(put("/api/time-entries/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours").value(6.0))
                .andExpect(jsonPath("$.description").value("Updated description"));
    }

    @Test
    void updateTimeEntry_returns200WhenOnlyHoursProvided() throws Exception {
        TimeEntryUpdateDto updateDto = new TimeEntryUpdateDto();
        updateDto.setHours(7.5);

        TimeEntryResponseDto updated = new TimeEntryResponseDto(
                1L, 10L, 5L, 1L, 7.5, "Backend development", new Date()
        );

        when(timeEntryService.updateTimeEntry(eq(1L), any(TimeEntryUpdateDto.class))).thenReturn(updated);

        mockMvc.perform(put("/api/time-entries/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hours").value(7.5))
                .andExpect(jsonPath("$.description").value("Backend development"));
    }

    @Test
    void updateTimeEntry_returns404WhenNotFound() throws Exception {
        TimeEntryUpdateDto updateDto = new TimeEntryUpdateDto();
        updateDto.setHours(5.0);

        when(timeEntryService.updateTimeEntry(eq(99L), any(TimeEntryUpdateDto.class)))
                .thenThrow(new ResourceNotFoundException("TimeEntry with id 99 not found"));

        mockMvc.perform(put("/api/time-entries/99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateDto)))
                .andExpect(status().isNotFound());
    }

    // ── DELETE /api/time-entries/{id} ─────────────────────────────────────────

    @Test
    void deleteTimeEntry_returns204WhenDeleted() throws Exception {
        doNothing().when(timeEntryService).deleteTimeEntry(1L);

        mockMvc.perform(delete("/api/time-entries/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteTimeEntry_returns404WhenNotFound() throws Exception {
        doThrow(new ResourceNotFoundException("TimeEntry with id 99 not found"))
                .when(timeEntryService).deleteTimeEntry(99L);

        mockMvc.perform(delete("/api/time-entries/99"))
                .andExpect(status().isNotFound());
    }
}