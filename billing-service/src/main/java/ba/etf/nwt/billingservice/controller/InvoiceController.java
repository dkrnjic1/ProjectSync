package ba.etf.nwt.billingservice.controller;

import ba.etf.nwt.billingservice.dto.InvoiceCreateDto;
import ba.etf.nwt.billingservice.dto.InvoiceResponseDto;
import ba.etf.nwt.billingservice.dto.InvoiceStatusUpdateDto;
import ba.etf.nwt.billingservice.dto.InvoiceUpdateDto;
import ba.etf.nwt.billingservice.service.InvoiceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    public List<InvoiceResponseDto> getAllInvoices() {
        return invoiceService.getAllInvoices();
    }

    @GetMapping("/{id}")
    public InvoiceResponseDto getInvoiceById(@PathVariable Long id) {
        return invoiceService.getInvoiceById(id);
    }

    @GetMapping("/project/{projectId}")
    public List<InvoiceResponseDto> getInvoicesByProject(@PathVariable Long projectId) {
        return invoiceService.getInvoicesByProjectId(projectId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponseDto createInvoice(@Valid @RequestBody InvoiceCreateDto dto) {
        return invoiceService.createInvoice(dto);
    }

    @PutMapping("/{id}")
    public InvoiceResponseDto updateInvoice(@PathVariable Long id,
                                            @Valid @RequestBody InvoiceUpdateDto dto) {
        return invoiceService.updateInvoice(id, dto);
    }

    @PatchMapping("/{id}/status")
    public InvoiceResponseDto updateInvoiceStatus(@PathVariable Long id,
                                                  @Valid @RequestBody InvoiceStatusUpdateDto dto) {
        return invoiceService.updateInvoiceStatus(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteInvoice(@PathVariable Long id) {
        invoiceService.deleteInvoice(id);
    }
}