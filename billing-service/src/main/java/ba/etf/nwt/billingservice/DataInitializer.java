package ba.etf.nwt.billingservice;

import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(InvoiceRepository invoiceRepository,
                               TimeEntryRepository timeEntryRepository) {
        return args -> {
            if (invoiceRepository.count() > 0 || timeEntryRepository.count() > 0) {
                return;
            }

            Invoice mobileShopApril = createInvoice(
                    invoiceRepository,
                    1L,
                    date("2026-04-30"),
                    80.0,
                    120.0,
                    InvoiceStatus.PARTIALLY_PAID,
                    "Uplacen je prvi dio fakture. Ostatak ide nakon potvrde payment integracije."
            );

            createTimeEntry(timeEntryRepository, mobileShopApril, 1L, 2L, 7.5,
                    "Backend arhitektura i gateway konfiguracija", date("2026-04-05"));
            createTimeEntry(timeEntryRepository, mobileShopApril, 1L, 5L, 5.0,
                    "Shopping cart UI priprema i osnovne komponente", date("2026-04-12"));
            createTimeEntry(timeEntryRepository, mobileShopApril, 1L, 6L, 6.0,
                    "Povezivanje invoice modula i provjera obracuna", date("2026-04-18"));

            recalculateInvoiceTotals(invoiceRepository, timeEntryRepository, mobileShopApril);

            Invoice mobileShopMay = createInvoice(
                    invoiceRepository,
                    1L,
                    date("2026-05-15"),
                    80.0,
                    60.0,
                    InvoiceStatus.SENT,
                    "Majski obracun za product catalog API, QA checklist i payment pripremu."
            );

            createTimeEntry(timeEntryRepository, mobileShopMay, 1L, 2L, 6.0,
                    "Product catalog API i pretraga proizvoda", date("2026-05-06"));
            createTimeEntry(timeEntryRepository, mobileShopMay, 1L, 5L, 4.0,
                    "QA deployment checklist i frontend smoke test", date("2026-05-12"));
            createTimeEntry(timeEntryRepository, mobileShopMay, 1L, 2L, 2.5,
                    "Payment integration analiza i blokirane stavke", date("2026-05-14"));

            recalculateInvoiceTotals(invoiceRepository, timeEntryRepository, mobileShopMay);

            Invoice analyticsInvoice = createInvoice(
                    invoiceRepository,
                    2L,
                    date("2026-05-10"),
                    75.0,
                    0.0,
                    InvoiceStatus.VIEWED,
                    "Klijent je pregledao fakturu za analytics dashboard i trazi CSV export prije placanja."
            );

            createTimeEntry(timeEntryRepository, analyticsInvoice, 2L, 5L, 4.5,
                    "Wireframes za dashboard i filtere", date("2026-05-03"));
            createTimeEntry(timeEntryRepository, analyticsInvoice, 2L, 2L, 5.0,
                    "Reporting API za revenue i project progress", date("2026-05-08"));
            createTimeEntry(timeEntryRepository, analyticsInvoice, 2L, 6L, 2.5,
                    "Plan CSV export modula", date("2026-05-09"));

            recalculateInvoiceTotals(invoiceRepository, timeEntryRepository, analyticsInvoice);

            Invoice betaInvoice = createInvoice(
                    invoiceRepository,
                    3L,
                    date("2026-04-28"),
                    70.0,
                    40.0,
                    InvoiceStatus.PAID,
                    "Beta support portal je zavrsen i faktura je placena nakon acceptance testiranja."
            );

            createTimeEntry(timeEntryRepository, betaInvoice, 3L, 6L, 7.0,
                    "Redesign support portal UX-a", date("2026-04-10"));
            createTimeEntry(timeEntryRepository, betaInvoice, 3L, 2L, 4.0,
                    "Migracija knowledge base clanaka", date("2026-04-18"));
            createTimeEntry(timeEntryRepository, betaInvoice, 3L, 6L, 5.0,
                    "Client acceptance testing i zatvaranje prijavljenih bugova", date("2026-04-25"));

            recalculateInvoiceTotals(invoiceRepository, timeEntryRepository, betaInvoice);
        };
    }

    private Invoice createInvoice(InvoiceRepository invoiceRepository,
                                  Long projectId,
                                  Date issueDate,
                                  Double hourlyRate,
                                  Double extraCosts,
                                  InvoiceStatus status,
                                  String clientComment) {
        Invoice invoice = new Invoice();
        invoice.setProjectId(projectId);
        invoice.setIssueDate(issueDate);
        invoice.setTotalHours(0.0);
        invoice.setHourlyRate(hourlyRate);
        invoice.setExtraCosts(extraCosts);
        invoice.setTotalAmount(extraCosts);
        invoice.setStatus(status);
        invoice.setClientComment(clientComment);
        return invoiceRepository.save(invoice);
    }

    private void createTimeEntry(TimeEntryRepository timeEntryRepository,
                                 Invoice invoice,
                                 Long projectId,
                                 Long userId,
                                 Double hours,
                                 String description,
                                 Date workDate) {
        TimeEntry entry = new TimeEntry();
        entry.setProjectId(projectId);
        entry.setUserId(userId);
        entry.setHours(hours);
        entry.setDescription(description);
        entry.setWorkDate(workDate);
        entry.setInvoice(invoice);
        timeEntryRepository.save(entry);
    }

    private void recalculateInvoiceTotals(InvoiceRepository invoiceRepository,
                                          TimeEntryRepository timeEntryRepository,
                                          Invoice invoice) {
        double totalHours = timeEntryRepository.findByInvoice_InvoiceId(invoice.getInvoiceId())
                .stream()
                .mapToDouble(TimeEntry::getHours)
                .sum();

        invoice.setTotalHours(totalHours);
        invoice.setTotalAmount((totalHours * invoice.getHourlyRate()) + invoice.getExtraCosts());
        invoiceRepository.save(invoice);
    }

    private Date date(String value) throws ParseException {
        return new SimpleDateFormat("yyyy-MM-dd").parse(value);
    }
}