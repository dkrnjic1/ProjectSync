package ba.etf.nwt.billingservice.repository;

import ba.etf.nwt.billingservice.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {
}