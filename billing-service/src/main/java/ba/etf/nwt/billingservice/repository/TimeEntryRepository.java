package ba.etf.nwt.billingservice.repository;

import ba.etf.nwt.billingservice.entity.TimeEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TimeEntryRepository extends JpaRepository<TimeEntry, Long> {
}