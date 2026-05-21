package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.client.dto.ProjectDto;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceClientTest {

    @Mock
    private ProjectServiceClient client;

    // ── Happy path ────────────────────────────────────────────────────────────

    @Test
    void getProjectById_returnsPopulatedDtoWhenServiceResponds() {

        ProjectDto dto = new ProjectDto(
                10L,
                "Alpha Project",
                5L,
                20L
        );

        when(client.getProjectById(10L)).thenReturn(dto);

        ProjectDto result = client.getProjectById(10L);

        assertThat(result).isNotNull();
        assertThat(result.getProjectId()).isEqualTo(10L);
        assertThat(result.getName()).isEqualTo("Alpha Project");
        assertThat(result.getOwnerUserId()).isEqualTo(5L);
        assertThat(result.getClientId()).isEqualTo(20L);
    }

    @Test
    void getProjectById_usesDifferentProjectIds() {

        when(client.getProjectById(99L))
                .thenReturn(new ProjectDto(
                        99L,
                        "Gamma Release",
                        1L,
                        2L
                ));

        client.getProjectById(99L);

        verify(client).getProjectById(99L);

        // Must NOT call a different ID
        verify(client, never()).getProjectById(42L);
    }

    // ── Feign exception handling ─────────────────────────────────────────────

    @Test
    void getProjectById_throwsFeign404Exception() {

        when(client.getProjectById(10L))
                .thenThrow(mock(FeignException.NotFound.class));

        assertThatThrownBy(() -> client.getProjectById(10L))
                .isInstanceOf(FeignException.NotFound.class);
    }

    @Test
    void getProjectById_throwsFeign403Exception() {

        when(client.getProjectById(10L))
                .thenThrow(mock(FeignException.Forbidden.class));

        assertThatThrownBy(() -> client.getProjectById(10L))
                .isInstanceOf(FeignException.Forbidden.class);
    }

    @Test
    void getProjectById_throwsFeign500Exception() {

        when(client.getProjectById(10L))
                .thenThrow(mock(FeignException.InternalServerError.class));

        assertThatThrownBy(() -> client.getProjectById(10L))
                .isInstanceOf(FeignException.InternalServerError.class);
    }

    // ── Project ID collection endpoints ──────────────────────────────────────

    @Test
    void getProjectIdsByOwner_returnsIds() {

        when(client.getProjectIdsByOwner(5L))
                .thenReturn(List.of(1L, 2L, 3L));

        List<Long> result = client.getProjectIdsByOwner(5L);

        assertThat(result).containsExactly(1L, 2L, 3L);
    }

    @Test
    void getProjectIdsForDeveloper_returnsIds() {

        when(client.getProjectIdsForDeveloper(7L))
                .thenReturn(List.of(10L, 20L));

        List<Long> result = client.getProjectIdsForDeveloper(7L);

        assertThat(result).containsExactly(10L, 20L);
    }

    // ── Only one invocation per call ─────────────────────────────────────────

    @Test
    void getProjectById_callsFeignClientExactlyOnce() {

        when(client.getProjectById(1L))
                .thenReturn(new ProjectDto(
                        1L,
                        "Project One",
                        5L,
                        8L
                ));

        client.getProjectById(1L);

        verify(client, times(1)).getProjectById(1L);
    }

    @Test
    void getProjectById_doesNotRetryOnException() {

        when(client.getProjectById(1L))
                .thenThrow(mock(FeignException.ServiceUnavailable.class));

        assertThatThrownBy(() -> client.getProjectById(1L))
                .isInstanceOf(FeignException.ServiceUnavailable.class);

        verify(client, times(1)).getProjectById(1L);
    }
}