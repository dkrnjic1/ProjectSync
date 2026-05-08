package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ProjectCacheService {

    private static final Logger log = LoggerFactory.getLogger(ProjectCacheService.class);
    private static final long STALE_AFTER_MINUTES = 2;

    private final ProjectCacheRepository projectCacheRepository;
    private final ProjectServiceClient projectServiceClient;

    public ProjectCacheService(ProjectCacheRepository projectCacheRepository,
                               ProjectServiceClient projectServiceClient) {
        this.projectCacheRepository = projectCacheRepository;
        this.projectServiceClient = projectServiceClient;
    }

    /**
     * Returns the project name from the local cache.
     * Falls back to "Unknown project" if the project has not been cached yet —
     * the caller should ensure syncProject() is called when a projectId is first seen.
     */
    public Optional<String> getProjectName(Long projectId) {
        return projectCacheRepository.findByProjectId(projectId)
                .map(ProjectCache::getName);
    }

    /**
     * Called whenever a new projectId is encountered (e.g. when creating a notification
     * or when the Project Service pushes a new-project event).
     * Idempotent: does nothing if a fresh entry already exists.
     */
    public void syncProject(Long projectId) {
        Optional<ProjectCache> existing = projectCacheRepository.findByProjectId(projectId);
        boolean isStale = existing.map(p ->
                p.getCachedAt().isBefore(LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES))
        ).orElse(true);

        if (!isStale) {
            return;
        }

        projectServiceClient.getProjectById(projectId).ifPresentOrElse(
                remote -> {
                    ProjectCache entry;

                    if (existing.isPresent()) {
                        entry = existing.get();

                        // NEVER change ID of existing entity
                        entry.setName(remote.getName());
                        entry.setCachedAt(LocalDateTime.now());

                    } else {
                        entry = new ProjectCache();
                        entry.setProjectId(remote.getId());
                        entry.setName(remote.getName());
                        entry.setCachedAt(LocalDateTime.now());
                    }
                    projectCacheRepository.save(entry);
                    log.info("Cached/updated project projectId={} name='{}'", projectId, remote.getName());
                },
                () -> log.warn("Could not sync project projectId={} — Project Service unreachable", projectId)
        );
    }

    /**
     * Scheduled refresh — runs every 15 minutes and re-fetches all stale entries.
     */
    @Scheduled(fixedRateString = "${project-cache.refresh-rate-ms:900000}")
    public void refreshStaleProjects() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES);
        List<ProjectCache> stale = projectCacheRepository.findStaleEntries(threshold);

        if (stale.isEmpty()) {
            log.debug("ProjectCacheService: no stale entries to refresh");
            return;
        }

        log.info("ProjectCacheService: refreshing {} stale entries", stale.size());
        stale.forEach(p -> syncProject(p.getProjectId()));
    }
}