package ba.etf.nwt.billingservice;

import ba.etf.nwt.billingservice.entity.Invoice;
import ba.etf.nwt.billingservice.entity.TimeEntry;
import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import ba.etf.nwt.billingservice.repository.InvoiceRepository;
import ba.etf.nwt.billingservice.repository.TimeEntryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.text.SimpleDateFormat;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(InvoiceRepository invoiceRepository, TimeEntryRepository timeEntryRepository) {
        return args -> {
            if (invoiceRepository.count() == 0 && timeEntryRepository.count() == 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

                Invoice invoice = new Invoice();
                invoice.setProjectId(1L);
                invoice.setIssueDate(sdf.parse("2026-03-31"));
                invoice.setTotalHours(7.0);
                invoice.setHourlyRate(80.0);
                invoice.setExtraCosts(40.0);
                invoice.setTotalAmount(600.0);
                invoice.setStatus(InvoiceStatus.SENT);
                invoice.setClientComment("Martovski obracun za razvoj login modula i baze");
                invoice = invoiceRepository.save(invoice);

                TimeEntry entry1 = new TimeEntry();
                entry1.setProjectId(1L);
                entry1.setUserId(2L);
                entry1.setHours(3.0);
                entry1.setDescription("Model baze i relacije");
                entry1.setWorkDate(sdf.parse("2026-03-27"));
                entry1.setInvoice(invoice);
                timeEntryRepository.save(entry1);

                TimeEntry entry2 = new TimeEntry();
                entry2.setProjectId(1L);
                entry2.setUserId(3L);
                entry2.setHours(2.5);
                entry2.setDescription("Login backend logika");
                entry2.setWorkDate(sdf.parse("2026-03-28"));
                entry2.setInvoice(invoice);
                timeEntryRepository.save(entry2);

                TimeEntry entry3 = new TimeEntry();
                entry3.setProjectId(1L);
                entry3.setUserId(3L);
                entry3.setHours(1.5);
                entry3.setDescription("Validacija prijave i testiranje");
                entry3.setWorkDate(sdf.parse("2026-03-29"));
                entry3.setInvoice(invoice);
                timeEntryRepository.save(entry3);
            }
        };
    }
}