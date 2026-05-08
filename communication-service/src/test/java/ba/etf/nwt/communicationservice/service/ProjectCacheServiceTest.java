package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.dto.ProjectServiceProjectDto;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectCacheServiceTest {

    @Mock
    private ProjectCacheRepository projectCacheRepository;

    @Mock
    private ProjectServiceClient projectServiceClient;

    @InjectMocks
    private ProjectCacheService projectCacheService;

    private ProjectCache freshEntry;
    private ProjectCache staleEntry;
    private ProjectServiceProjectDto remoteDto;

    // STALE_AFTER_MINUTES = 30 (matches constant in service)
    private static final long STALE_AFTER_MINUTES = 30;

    @BeforeEach
    void setUp() {
        freshEntry = new ProjectCache(10L, "Alpha Project", LocalDateTime.now());

        staleEntry = new ProjectCache(10L, "Alpha Project",
                LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES + 5));

        remoteDto = new ProjectServiceProjectDto(10L, "Alpha Project v2");
    }

    // ── getProjectName ────────────────────────────────────────────────────────

    @Test
    void getProjectName_returnsNameWhenEntryExists() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(freshEntry));

        Optional<String> result = projectCacheService.getProjectName(10L);

        assertThat(result).isPresent().hasValue("Alpha Project");
    }

    @Test
    void getProjectName_returnsEmptyWhenEntryAbsent() {
        when(projectCacheRepository.findByProjectId(99L)).thenReturn(Optional.empty());

        Optional<String> result = projectCacheService.getProjectName(99L);

        assertThat(result).isEmpty();
    }

    @Test
    void getProjectName_doesNotCallRemoteService() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(freshEntry));

        projectCacheService.getProjectName(10L);

        verifyNoInteractions(projectServiceClient);
    }

    // ── syncProject — entry absent (first time seen) ─────────────────────────

    @Test
    void syncProject_fetchesAndCachesWhenNoEntryExists() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.empty());
        when(projectServiceClient.getProjectById(10L)).thenReturn(Optional.of(remoteDto));
        when(projectCacheRepository.save(any(ProjectCache.class))).thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor = ArgumentCaptor.forClass(ProjectCache.class);
        verify(projectCacheRepository).save(captor.capture());
        ProjectCache saved = captor.getValue();
        assertThat(saved.getProjectId()).isEqualTo(10L);
        assertThat(saved.getName()).isEqualTo("Alpha Project v2");
        assertThat(saved.getCachedAt()).isNotNull();
    }

    @Test
    void syncProject_setsCachedAtToApproximatelyNow() {
        LocalDateTime before = LocalDateTime.now().minusSeconds(1);
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.empty());
        when(projectServiceClient.getProjectById(10L)).thenReturn(Optional.of(remoteDto));
        when(projectCacheRepository.save(any(ProjectCache.class))).thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor = ArgumentCaptor.forClass(ProjectCache.class);
        verify(projectCacheRepository).save(captor.capture());
        assertThat(captor.getValue().getCachedAt()).isAfter(before);
    }

    // ── syncProject — entry is fresh (must be a no-op) ───────────────────────

    @Test
    void syncProject_skipsWhenEntryIsFresh() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(freshEntry));

        projectCacheService.syncProject(10L);

        // Must not touch the remote service or the repository save path
        verifyNoInteractions(projectServiceClient);
        verify(projectCacheRepository, never()).save(any());
    }

    @Test
    void syncProject_treatsJustUnderThresholdAsFresh() {
        // cachedAt = 29 minutes ago — just inside the "fresh" window
        ProjectCache justFresh = new ProjectCache(10L, "Alpha Project",
                LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES - 1));
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(justFresh));

        projectCacheService.syncProject(10L);

        verifyNoInteractions(projectServiceClient);
        verify(projectCacheRepository, never()).save(any());
    }

    // ── syncProject — entry is stale (must refresh) ───────────────────────────

    @Test
    void syncProject_updatesExistingEntryWhenStale() {

        LocalDateTime oldCachedAt = staleEntry.getCachedAt();

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(staleEntry));

        when(projectServiceClient.getProjectById(10L))
                .thenReturn(Optional.of(remoteDto));

        when(projectCacheRepository.save(any(ProjectCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor =
                ArgumentCaptor.forClass(ProjectCache.class);

        verify(projectCacheRepository).save(captor.capture());

        assertThat(captor.getValue()).isSameAs(staleEntry);

        assertThat(captor.getValue().getName())
                .isEqualTo("Alpha Project v2");

        assertThat(captor.getValue().getCachedAt())
                .isAfter(oldCachedAt);
    }

    @Test
    void syncProject_updatesProjectIdFromRemoteOnStaleEntry() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(staleEntry));
        when(projectServiceClient.getProjectById(10L)).thenReturn(Optional.of(remoteDto));
        when(projectCacheRepository.save(any(ProjectCache.class))).thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor = ArgumentCaptor.forClass(ProjectCache.class);
        verify(projectCacheRepository).save(captor.capture());
        assertThat(captor.getValue().getProjectId()).isEqualTo(remoteDto.getId());
    }

    // ── syncProject — remote service unavailable ──────────────────────────────

    @Test
    void syncProject_doesNotSaveWhenRemoteServiceUnavailable() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.empty());
        when(projectServiceClient.getProjectById(10L)).thenReturn(Optional.empty());

        // Must not throw, must not save
        projectCacheService.syncProject(10L);

        verify(projectCacheRepository, never()).save(any());
    }

    @Test
    void syncProject_doesNotSaveWhenRemoteReturnsEmptyOnStaleEntry() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(staleEntry));
        when(projectServiceClient.getProjectById(10L)).thenReturn(Optional.empty());

        projectCacheService.syncProject(10L);

        verify(projectCacheRepository, never()).save(any());
    }

    @Test
    void syncProject_isIdempotentOnConsecutiveCallsWhileFresh() {
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(freshEntry));

        // Calling twice must still result in zero remote calls
        projectCacheService.syncProject(10L);
        projectCacheService.syncProject(10L);

        verifyNoInteractions(projectServiceClient);
        verify(projectCacheRepository, never()).save(any());
    }

    // ── refreshStaleProjects ──────────────────────────────────────────────────

    @Test
    void refreshStaleProjects_callsSyncForEachStaleEntry() {
        ProjectCache stale1 = new ProjectCache(10L, "Alpha", LocalDateTime.now().minusHours(2));
        ProjectCache stale2 = new ProjectCache(20L, "Beta",  LocalDateTime.now().minusHours(3));

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of(stale1, stale2));

        // For each stale id, the sync call will find the stale entry again and call remote
        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(stale1));
        when(projectCacheRepository.findByProjectId(20L)).thenReturn(Optional.of(stale2));
        when(projectServiceClient.getProjectById(10L))
                .thenReturn(Optional.of(new ProjectServiceProjectDto(10L, "Alpha Updated")));
        when(projectServiceClient.getProjectById(20L))
                .thenReturn(Optional.of(new ProjectServiceProjectDto(20L, "Beta Updated")));
        when(projectCacheRepository.save(any(ProjectCache.class))).thenAnswer(i -> i.getArgument(0));

        projectCacheService.refreshStaleProjects();

        verify(projectServiceClient).getProjectById(10L);
        verify(projectServiceClient).getProjectById(20L);
        verify(projectCacheRepository, times(2)).save(any(ProjectCache.class));
    }

    @Test
    void refreshStaleProjects_doesNothingWhenNoStaleEntries() {
        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of());

        projectCacheService.refreshStaleProjects();

        verifyNoInteractions(projectServiceClient);
        verify(projectCacheRepository, never()).save(any());
    }

    @Test
    void refreshStaleProjects_passesThresholdBasedOnCurrentTime() {
        LocalDateTime before = LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES + 1);
        LocalDateTime after  = LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES - 1);

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of());

        projectCacheService.refreshStaleProjects();

        ArgumentCaptor<LocalDateTime> captor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(projectCacheRepository).findStaleEntries(captor.capture());
        LocalDateTime threshold = captor.getValue();

        // The threshold must be approximately (now - 30 minutes)
        assertThat(threshold).isAfter(before).isBefore(after);
    }

    @Test
    void refreshStaleProjects_continuesRefreshingWhenOneRemoteCallFails() {
        ProjectCache stale1 = new ProjectCache(10L, "Alpha", LocalDateTime.now().minusHours(2));
        ProjectCache stale2 = new ProjectCache(20L, "Beta",  LocalDateTime.now().minusHours(2));

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of(stale1, stale2));

        when(projectCacheRepository.findByProjectId(10L)).thenReturn(Optional.of(stale1));
        when(projectCacheRepository.findByProjectId(20L)).thenReturn(Optional.of(stale2));

        // First project service call fails, second succeeds
        when(projectServiceClient.getProjectById(10L)).thenReturn(Optional.empty());
        when(projectServiceClient.getProjectById(20L))
                .thenReturn(Optional.of(new ProjectServiceProjectDto(20L, "Beta Updated")));
        when(projectCacheRepository.save(any(ProjectCache.class))).thenAnswer(i -> i.getArgument(0));

        projectCacheService.refreshStaleProjects();

        // stale1 not saved (remote empty), stale2 saved
        verify(projectCacheRepository, times(1)).save(any(ProjectCache.class));
        verify(projectServiceClient).getProjectById(10L);
        verify(projectServiceClient).getProjectById(20L);
    }
}