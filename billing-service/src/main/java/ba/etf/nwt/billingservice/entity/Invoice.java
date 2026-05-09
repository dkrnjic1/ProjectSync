package ba.etf.nwt.billingservice.entity;

import ba.etf.nwt.billingservice.model.enums.InvoiceStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "invoice")
@Data
@NoArgsConstructor
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "issue_date", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date issueDate;

    @Column(name = "total_hours", nullable = false)
    private Double totalHours;

    @Column(name = "hourly_rate", nullable = false)
    private Double hourlyRate;

    @Column(name = "extra_costs", nullable = false)
    private Double extraCosts;

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private InvoiceStatus status;

    @Column(name = "client_comment")
    private String clientComment;

    @OneToMany(mappedBy = "invoice", fetch = FetchType.LAZY,
            cascade = CascadeType.ALL)
    private List<TimeEntry> timeEntries = new ArrayList<>();
}