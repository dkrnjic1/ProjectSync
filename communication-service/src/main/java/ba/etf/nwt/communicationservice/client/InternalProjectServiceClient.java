package ba.etf.nwt.communicationservice.client;

import ba.etf.nwt.communicationservice.client.dto.ProjectDto;
import ba.etf.nwt.communicationservice.config.InternalFeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "project-service",
        contextId = "internalProjectClient",
        configuration = InternalFeignConfig.class
)
public interface InternalProjectServiceClient {

    @GetMapping("api/projects/internal/projects/{id}")
    ProjectDto getInternalProject(@PathVariable Long id);
}