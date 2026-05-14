package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.client.dto.ProjectDto;
import ba.etf.nwt.communicationservice.entity.ProjectCache;
import ba.etf.nwt.communicationservice.repository.ProjectCacheRepository;
import feign.FeignException;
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
    private ProjectDto remoteDto;

    private static final long STALE_AFTER_MINUTES = 30;

    @BeforeEach
    void setUp() {

        freshEntry = new ProjectCache(
                10L,
                "Alpha Project",
                3L,
                4L,
                LocalDateTime.now()
        );

        staleEntry = new ProjectCache(
                10L,
                "Alpha Project",
                3L,
                4L,
                LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES + 5)
        );

        remoteDto = new ProjectDto(
                10L,
                "Alpha Project v2",
                5L,
                20L
        );
    }

    // ── getProjectName ────────────────────────────────────────────────────────

    @Test
    void getProjectName_returnsNameWhenEntryExists() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(freshEntry));

        Optional<String> result =
                projectCacheService.getProjectName(10L);

        assertThat(result)
                .isPresent()
                .hasValue("Alpha Project");
    }

    @Test
    void getProjectName_returnsEmptyWhenEntryAbsent() {

        when(projectCacheRepository.findByProjectId(99L))
                .thenReturn(Optional.empty());

        Optional<String> result =
                projectCacheService.getProjectName(99L);

        assertThat(result).isEmpty();
    }

    @Test
    void getProjectName_doesNotCallRemoteService() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(freshEntry));

        projectCacheService.getProjectName(10L);

        verifyNoInteractions(projectServiceClient);
    }

    // ── syncProject — no cache entry ─────────────────────────────────────────

    @Test
    void syncProject_fetchesAndCachesWhenNoEntryExists() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.empty());

        when(projectServiceClient.getProjectById(10L))
                .thenReturn(remoteDto);

        when(projectCacheRepository.save(any(ProjectCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor =
                ArgumentCaptor.forClass(ProjectCache.class);

        verify(projectCacheRepository).save(captor.capture());

        ProjectCache saved = captor.getValue();

        assertThat(saved.getProjectId()).isEqualTo(10L);
        assertThat(saved.getName()).isEqualTo("Alpha Project v2");
        assertThat(saved.getCachedAt()).isNotNull();
    }

    @Test
    void syncProject_setsCachedAtToApproximatelyNow() {

        LocalDateTime before = LocalDateTime.now().minusSeconds(1);

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.empty());

        when(projectServiceClient.getProjectById(10L))
                .thenReturn(remoteDto);

        when(projectCacheRepository.save(any(ProjectCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor =
                ArgumentCaptor.forClass(ProjectCache.class);

        verify(projectCacheRepository).save(captor.capture());

        assertThat(captor.getValue().getCachedAt())
                .isAfter(before);
    }

    // ── syncProject — fresh entry ────────────────────────────────────────────

    @Test
    void syncProject_skipsWhenEntryIsFresh() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(freshEntry));

        projectCacheService.syncProject(10L);

        verifyNoInteractions(projectServiceClient);

        verify(projectCacheRepository, never())
                .save(any());
    }

    @Test
    void syncProject_treatsJustUnderThresholdAsFresh() {

        ProjectCache justFresh = new ProjectCache(
                10L,
                "Alpha Project",
                3l,
                4l,
                LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES - 1)
        );

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(justFresh));

        projectCacheService.syncProject(10L);

        verifyNoInteractions(projectServiceClient);

        verify(projectCacheRepository, never())
                .save(any());
    }

    // ── syncProject — stale entry ────────────────────────────────────────────

    @Test
    void syncProject_updatesExistingEntryWhenStale() {

        LocalDateTime oldCachedAt = staleEntry.getCachedAt();

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(staleEntry));

        when(projectServiceClient.getProjectById(10L))
                .thenReturn(remoteDto);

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
    void syncProject_keepsExistingProjectIdOnStaleEntry() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(staleEntry));

        when(projectServiceClient.getProjectById(10L))
                .thenReturn(remoteDto);

        when(projectCacheRepository.save(any(ProjectCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        projectCacheService.syncProject(10L);

        ArgumentCaptor<ProjectCache> captor =
                ArgumentCaptor.forClass(ProjectCache.class);

        verify(projectCacheRepository).save(captor.capture());

        // Existing entity ID must NEVER change
        assertThat(captor.getValue().getProjectId())
                .isEqualTo(10L);
    }

    // ── syncProject — remote failure ─────────────────────────────────────────

    @Test
    void syncProject_doesNotSaveWhenRemoteThrows404() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.empty());

        when(projectServiceClient.getProjectById(10L))
                .thenThrow(mock(FeignException.NotFound.class));

        projectCacheService.syncProject(10L);

        verify(projectCacheRepository, never())
                .save(any());
    }

    @Test
    void syncProject_doesNotSaveWhenRemoteThrows500() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(staleEntry));

        when(projectServiceClient.getProjectById(10L))
                .thenThrow(mock(FeignException.InternalServerError.class));

        projectCacheService.syncProject(10L);

        verify(projectCacheRepository, never())
                .save(any());
    }

    @Test
    void syncProject_isIdempotentOnConsecutiveCallsWhileFresh() {

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(freshEntry));

        projectCacheService.syncProject(10L);
        projectCacheService.syncProject(10L);

        verifyNoInteractions(projectServiceClient);

        verify(projectCacheRepository, never())
                .save(any());
    }

    // ── refreshStaleProjects ─────────────────────────────────────────────────

    @Test
    void refreshStaleProjects_callsSyncForEachStaleEntry() {

        ProjectCache stale1 = new ProjectCache(
                10L,
                "Alpha",
                3L,
                4L,
                LocalDateTime.now().minusHours(2)
        );

        ProjectCache stale2 = new ProjectCache(
                20L,
                "Beta",
                3L,
                4L,
                LocalDateTime.now().minusHours(3)
        );

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of(stale1, stale2));

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(stale1));

        when(projectCacheRepository.findByProjectId(20L))
                .thenReturn(Optional.of(stale2));

        when(projectServiceClient.getProjectById(10L))
                .thenReturn(new ProjectDto(
                        10L,
                        "Alpha Updated",
                        1L,
                        2L
                ));

        when(projectServiceClient.getProjectById(20L))
                .thenReturn(new ProjectDto(
                        20L,
                        "Beta Updated",
                        1L,
                        2L
                ));

        when(projectCacheRepository.save(any(ProjectCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        projectCacheService.refreshStaleProjects();

        verify(projectServiceClient).getProjectById(10L);
        verify(projectServiceClient).getProjectById(20L);

        verify(projectCacheRepository, times(2))
                .save(any(ProjectCache.class));
    }

    @Test
    void refreshStaleProjects_doesNothingWhenNoStaleEntries() {

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of());

        projectCacheService.refreshStaleProjects();

        verifyNoInteractions(projectServiceClient);

        verify(projectCacheRepository, never())
                .save(any());
    }

    @Test
    void refreshStaleProjects_passesThresholdBasedOnCurrentTime() {

        LocalDateTime before =
                LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES + 1);

        LocalDateTime after =
                LocalDateTime.now().minusMinutes(STALE_AFTER_MINUTES - 1);

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of());

        projectCacheService.refreshStaleProjects();

        ArgumentCaptor<LocalDateTime> captor =
                ArgumentCaptor.forClass(LocalDateTime.class);

        verify(projectCacheRepository)
                .findStaleEntries(captor.capture());

        LocalDateTime threshold = captor.getValue();

        assertThat(threshold)
                .isAfter(before)
                .isBefore(after);
    }

    @Test
    void refreshStaleProjects_continuesRefreshingWhenOneRemoteCallFails() {

        ProjectCache stale1 = new ProjectCache(
                10L,
                "Alpha",
                3L,
                4L,
                LocalDateTime.now().minusHours(2)
        );

        ProjectCache stale2 = new ProjectCache(
                20L,
                "Beta",
                3L,
                4L,
                LocalDateTime.now().minusHours(2)
        );

        when(projectCacheRepository.findStaleEntries(any(LocalDateTime.class)))
                .thenReturn(List.of(stale1, stale2));

        when(projectCacheRepository.findByProjectId(10L))
                .thenReturn(Optional.of(stale1));

        when(projectCacheRepository.findByProjectId(20L))
                .thenReturn(Optional.of(stale2));

        when(projectServiceClient.getProjectById(10L))
                .thenThrow(mock(FeignException.ServiceUnavailable.class));

        when(projectServiceClient.getProjectById(20L))
                .thenReturn(new ProjectDto(
                        20L,
                        "Beta Updated",
                        1L,
                        2L
                ));

        when(projectCacheRepository.save(any(ProjectCache.class)))
                .thenAnswer(i -> i.getArgument(0));

        projectCacheService.refreshStaleProjects();

        verify(projectCacheRepository, times(1))
                .save(any(ProjectCache.class));

        verify(projectServiceClient).getProjectById(10L);
        verify(projectServiceClient).getProjectById(20L);
    }
}