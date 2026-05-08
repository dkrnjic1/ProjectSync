package ba.etf.nwt.communicationservice.service;

import ba.etf.nwt.communicationservice.client.ProjectServiceClient;
import ba.etf.nwt.communicationservice.dto.ProjectServiceProjectDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectServiceClientTest {

    @Mock
    private RestTemplate restTemplate;

    // Constructed manually so we can inject the base URL string
    private ProjectServiceClient client;

    private static final String BASE_URL = "http://project-service/api/projects";

    @BeforeEach
    void setUp() {
        client = new ProjectServiceClient(restTemplate);
    }

    // ── Happy path ────────────────────────────────────────────────────────────

    @Test
    void getProjectById_returnsPopulatedDtoWhenServiceResponds() {
        ProjectServiceProjectDto dto = new ProjectServiceProjectDto(10L, "Alpha Project");
        when(restTemplate.getForObject(
                BASE_URL + "/10",
                ProjectServiceProjectDto.class))
                .thenReturn(dto);

        Optional<ProjectServiceProjectDto> result = client.getProjectById(10L);

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(10L);
        assertThat(result.get().getName()).isEqualTo("Alpha Project");
    }

    @Test
    void getProjectById_buildsCorrectUrlFromProjectId() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenReturn(new ProjectServiceProjectDto(42L, "Beta Sprint"));

        client.getProjectById(42L);

        verify(restTemplate).getForObject(
                BASE_URL + "/42",
                ProjectServiceProjectDto.class);
    }

    @Test
    void getProjectById_usesDifferentProjectIdsInUrl() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenReturn(new ProjectServiceProjectDto(99L, "Gamma Release"));

        client.getProjectById(99L);

        verify(restTemplate).getForObject(
                BASE_URL + "/99",
                ProjectServiceProjectDto.class);
        // Must NOT call the url for a different id
        verify(restTemplate, never()).getForObject(
                BASE_URL + "/api/projects/42",
                ProjectServiceProjectDto.class);
    }

    // ── Null body (404 or empty response) ────────────────────────────────────

    @Test
    void getProjectById_returnsEmptyWhenServiceReturnsNull() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenReturn(null);

        Optional<ProjectServiceProjectDto> result = client.getProjectById(10L);

        assertThat(result).isEmpty();
    }

    // ── RestClientException family — all must return empty, never throw ───────

    @Test
    void getProjectById_returnsEmptyOnGenericRestClientException() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenThrow(new RestClientException("connection refused"));

        Optional<ProjectServiceProjectDto> result = client.getProjectById(10L);

        assertThat(result).isEmpty();
    }

    @Test
    void getProjectById_returnsEmptyOn404HttpClientError() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenThrow(HttpClientErrorException.NotFound.create(
                        org.springframework.http.HttpStatus.NOT_FOUND,
                        "Not Found", null, null, null));

        Optional<ProjectServiceProjectDto> result = client.getProjectById(10L);

        assertThat(result).isEmpty();
    }

    @Test
    void getProjectById_returnsEmptyOn500HttpServerError() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenThrow(HttpServerErrorException.InternalServerError.create(
                        org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR,
                        "Internal Server Error", null, null, null));

        Optional<ProjectServiceProjectDto> result = client.getProjectById(10L);

        assertThat(result).isEmpty();
    }

    @Test
    void getProjectById_returnsEmptyOnNetworkTimeout() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenThrow(new ResourceAccessException("Read timed out"));

        Optional<ProjectServiceProjectDto> result = client.getProjectById(10L);

        assertThat(result).isEmpty();
    }

    // ── Only one call per invocation ─────────────────────────────────────────

    @Test
    void getProjectById_callsRestTemplateExactlyOnce() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenReturn(new ProjectServiceProjectDto(1L, "Project One"));

        client.getProjectById(1L);

        verify(restTemplate, times(1)).getForObject(anyString(), eq(ProjectServiceProjectDto.class));
    }

    @Test
    void getProjectById_doesNotRetryOnException() {
        when(restTemplate.getForObject(anyString(), eq(ProjectServiceProjectDto.class)))
                .thenThrow(new RestClientException("timeout"));

        client.getProjectById(1L);

        // Must give up after the first failed attempt — no silent retry
        verify(restTemplate, times(1)).getForObject(anyString(), eq(ProjectServiceProjectDto.class));
    }
}