package ba.etf.nwt.userservice.controller;

import ba.etf.nwt.userservice.dto.UserCreateDto;
import ba.etf.nwt.userservice.dto.UserResponseDto;
import ba.etf.nwt.userservice.dto.UserStatusUpdateDto;
import ba.etf.nwt.userservice.exception.GlobalExceptionHandler;
import ba.etf.nwt.userservice.exception.ResourceNotFoundException;
import ba.etf.nwt.userservice.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserControllerTest {

    private final UserService userService = mock(UserService.class);
    private final MockMvc mockMvc = MockMvcBuilders
            .standaloneSetup(new UserController(userService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void getAllUsers_shouldReturnUsers() throws Exception {
        when(userService.getAllUsers()).thenReturn(List.of(
                new UserResponseDto(1L, 1L, "ADMIN", "Amina Admin", "amina@projectsync.ba", true)
        ));

        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Amina Admin"));
    }

    @Test
    void getUserById_shouldReturnUser_whenExists() throws Exception {
        when(userService.getUserById(1L))
                .thenReturn(new UserResponseDto(1L, 1L, "ADMIN", "Amina Admin", "amina@projectsync.ba", true));

        mockMvc.perform(get("/api/users/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("amina@projectsync.ba"));
    }

    @Test
    void getUserById_shouldReturn404_whenNotFound() throws Exception {
        when(userService.getUserById(999L))
                .thenThrow(new ResourceNotFoundException("User not found with id: 999"));

        mockMvc.perform(get("/api/users/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("not_found"));
    }

    @Test
    void createUser_shouldReturnCreated_whenValid() throws Exception {
        UserCreateDto dto = new UserCreateDto();
        dto.setRoleId(2L);
        dto.setFullName("Test User");
        dto.setEmail("test@projectsync.ba");
        dto.setPassword("test123");
        dto.setActive(true);

        when(userService.createUser(any(UserCreateDto.class)))
                .thenReturn(new UserResponseDto(5L, 2L, "CONTRIBUTOR", "Test User", "test@projectsync.ba", true));

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.roleName").value("CONTRIBUTOR"));
    }

    @Test
    void createUser_shouldReturn400_whenInvalid() throws Exception {
        UserCreateDto dto = new UserCreateDto();
        dto.setRoleId(2L);
        dto.setFullName("");
        dto.setEmail("not-valid-email");
        dto.setPassword("123");
        dto.setActive(true);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("validation"));
    }

    @Test
    void updateUserStatus_shouldReturnUpdatedUser() throws Exception {
        UserStatusUpdateDto dto = new UserStatusUpdateDto();
        dto.setActive(false);

        when(userService.updateUserStatus(eq(1L), any(UserStatusUpdateDto.class)))
                .thenReturn(new UserResponseDto(1L, 1L, "ADMIN", "Amina Admin", "amina@projectsync.ba", false));

        mockMvc.perform(patch("/api/users/1/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void searchUsers_shouldReturnMatchedUsers() throws Exception {
        when(userService.searchUsers("amina")).thenReturn(List.of(
                new UserResponseDto(1L, 1L, "ADMIN", "Amina Admin", "amina@projectsync.ba", true)
        ));

        mockMvc.perform(get("/api/users/search")
                        .param("keyword", "amina"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value("amina@projectsync.ba"));
    }

    @Test
    void getUsersByActive_shouldReturnActiveUsers() throws Exception {
        when(userService.getUsersByActive(true)).thenReturn(List.of(
                new UserResponseDto(1L, 1L, "ADMIN", "Amina Admin", "amina@projectsync.ba", true)
        ));

        mockMvc.perform(get("/api/users/active/true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].active").value(true));
    }

    @Test
    void deactivateUsersByRole_shouldReturnDeactivatedUsers() throws Exception {
        when(userService.deactivateUsersByRole(1L)).thenReturn(List.of(
                new UserResponseDto(1L, 1L, "ADMIN", "Amina Admin", "amina@projectsync.ba", false)
        ));

        mockMvc.perform(patch("/api/users/role/1/deactivate"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].active").value(false));
    }
}