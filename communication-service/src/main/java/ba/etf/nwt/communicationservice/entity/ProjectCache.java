package ba.etf.nwt.communicationservice.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "project_cache")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectCache {

    @Id
    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "ownerUserId", nullable = false)
    private Long ownerUserId;

    @Column(name = "clientId", nullable = false)
    private Long clientId;

    @Column(name = "cached_at", nullable = false)
    private LocalDateTime cachedAt;
}
