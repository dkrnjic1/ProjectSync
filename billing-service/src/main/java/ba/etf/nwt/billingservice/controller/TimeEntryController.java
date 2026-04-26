package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.TimeEntryCreateDto;
import ba.etf.nwt.billingservice.dto.TimeEntryResponseDto;
import ba.etf.nwt.billingservice.dto.TimeEntryUpdateDto;
import ba.etf.nwt.billingservice.service.TimeEntryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/time-entries")
public class TimeEntryController {

    private final TimeEntryService timeEntryService;

    public TimeEntryController(TimeEntryService timeEntryService) {
        this.timeEntryService = timeEntryService;
    }

    @GetMapping
    public List<TimeEntryResponseDto> getAllTimeEntries() {
        return timeEntryService.getAllTimeEntries();
    }

    @GetMapping("/{id}")
    public TimeEntryResponseDto getTimeEntryById(@PathVariable Long id) {
        return timeEntryService.getTimeEntryById(id);
    }

    @GetMapping("/project/{projectId}")
    public List<TimeEntryResponseDto> getTimeEntriesByProject(@PathVariable Long projectId) {
        return timeEntryService.getTimeEntriesByProjectId(projectId);
    }

    @GetMapping("/invoice/{invoiceId}")
    public List<TimeEntryResponseDto> getTimeEntriesByInvoice(@PathVariable Long invoiceId) {
        return timeEntryService.getTimeEntriesByInvoiceId(invoiceId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TimeEntryResponseDto createTimeEntry(@Valid @RequestBody TimeEntryCreateDto dto) {
        return timeEntryService.createTimeEntry(dto);
    }

    @PutMapping("/{id}")
    public TimeEntryResponseDto updateTimeEntry(@PathVariable Long id,
                                                @Valid @RequestBody TimeEntryUpdateDto dto) {
        return timeEntryService.updateTimeEntry(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTimeEntry(@PathVariable Long id) {
        timeEntryService.deleteTimeEntry(id);
    }
}