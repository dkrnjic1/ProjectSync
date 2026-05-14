package ba.etf.nwt.billingservice.client;

import ba.etf.nwt.billingservice.client.dto.ProjectDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Feign client for the project-service (Eureka: "project-service").
 *
 * Two usage patterns:
 *
 *  1. getProjectById         — single project detail for ownership/client checks
 *                              used by InvoiceAuthorizationService
 *
 *  2. getProjectIds*         — returns only IDs for invoice list scoping
 *                              used by InvoiceService to filter invoices by projectId
 *
 * These calls forward the current user's security headers automatically via
 * a Feign RequestInterceptor (see FeignSecurityConfig), so the project-service
 * applies its own visibility checks. The billing service trusts the result.
 *
 * You must add these three endpoints to ProjectController in project-service:
 *   GET /api/projects/ids/owner/{ownerUserId}   → List<Long>
 *   GET /api/projects/ids/developer/{userId}    → List<Long>
 *   GET /api/projects/ids/client/{clientId}     → List<Long>
 * (See REPOSITORY_ADDITIONS.java for the full controller snippets.)
 */
@FeignClient(name = "project-service", path = "/api/projects")
public interface ProjectServiceClient {

    /** Full project detail — used for per-invoice ownership checks */
    @GetMapping("/{projectId}")
    ProjectDto getProjectById(@PathVariable("projectId") Long projectId);

    /** IDs of all projects owned by a LEAD */
    @GetMapping("/ids/owner/{ownerUserId}")
    List<Long> getProjectIdsByOwner(@PathVariable("ownerUserId") Long ownerUserId);

    /** IDs of all projects a DEVELOPER is assigned to (via tasks) */
    @GetMapping("/ids/developer/{userId}")
    List<Long> getProjectIdsForDeveloper(@PathVariable("userId") Long userId);

    /** IDs of all projects associated with a CLIENT */
    @GetMapping("/ids/client/{clientId}")
    List<Long> getProjectIdsByClient(@PathVariable("clientId") Long clientId);
}