package ba.etf.nwt.communicationservice.client;

import ba.etf.nwt.communicationservice.dto.ProjectServiceProjectDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

@Component
public class ProjectServiceClient {

    private final RestTemplate restTemplate;

    private final String projectServiceUrl = "http://project-service/api/projects";

    public ProjectServiceClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public Optional<ProjectServiceProjectDto> getProjectById(Long projectId) {
        try {
            String url =  projectServiceUrl + "/" + projectId;
            ProjectServiceProjectDto dto = restTemplate.getForObject(url, ProjectServiceProjectDto.class);
            return Optional.ofNullable(dto);
        } catch (RestClientException e) {
            return Optional.empty();
        }
    }
}