package ba.etf.nwt.userservice.controller;

import ba.etf.nwt.userservice.dto.RoleCreateDto;
import ba.etf.nwt.userservice.dto.RoleResponseDto;
import ba.etf.nwt.userservice.exception.GlobalExceptionHandler;
import ba.etf.nwt.userservice.exception.ResourceNotFoundException;
import ba.etf.nwt.userservice.service.RoleService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RoleControllerTest {

    private final RoleService roleService = mock(RoleService.class);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new RoleController(roleService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void getAllRoles_shouldReturnRoles() throws Exception {
        when(roleService.getAllRoles()).thenReturn(List.of(
                new RoleResponseDto(1L, "ADMIN"),
                new RoleResponseDto(2L, "CLIENT")
        ));

        mockMvc.perform(get("/api/roles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("ADMIN"))
                .andExpect(jsonPath("$[1].name").value("CLIENT"));
    }

    @Test
    void getRoleById_shouldReturnRole_whenExists() throws Exception {
        when(roleService.getRoleById(1L)).thenReturn(new RoleResponseDto(1L, "ADMIN"));

        mockMvc.perform(get("/api/roles/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("ADMIN"));
    }

    @Test
    void getRoleById_shouldReturn404_whenNotFound() throws Exception {
        when(roleService.getRoleById(99L)).thenThrow(new ResourceNotFoundException("Role not found with id: 99"));

        mockMvc.perform(get("/api/roles/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void createRole_shouldReturnCreated_whenValid() throws Exception {
        RoleCreateDto dto = new RoleCreateDto();
        dto.setName("MANAGER");

        when(roleService.createRole(any(RoleCreateDto.class)))
                .thenReturn(new RoleResponseDto(3L, "MANAGER"));

        mockMvc.perform(post("/api/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("MANAGER"));
    }

    @Test
    void createRole_shouldReturn400_whenInvalid() throws Exception {
        RoleCreateDto dto = new RoleCreateDto();
        dto.setName("");

        mockMvc.perform(post("/api/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }
}