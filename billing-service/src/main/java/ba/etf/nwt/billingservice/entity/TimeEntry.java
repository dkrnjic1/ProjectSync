package ba.etf.nwt.billingservice.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Entity
@Table(name = "time_entry")
@Data
@NoArgsConstructor
public class TimeEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "time_entry_id")
    private Long timeEntryId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    /*@Column(name = "invoice_id", nullable = false)
    private Long invoiceId;*/

    @Column(name = "hours", nullable = false)
    private Double hours;

    @Column(name = "description")
    private String description;

    @Column(name = "work_date", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date workDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;
}