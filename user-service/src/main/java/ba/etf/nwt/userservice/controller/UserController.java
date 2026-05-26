package ba.etf.nwt.userservice.controller;

import ba.etf.nwt.userservice.dto.UserCreateDto;
import ba.etf.nwt.userservice.dto.UserResponseDto;
import ba.etf.nwt.userservice.dto.UserStatusUpdateDto;
import ba.etf.nwt.userservice.dto.UserUpdateDto;
import ba.etf.nwt.userservice.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import ba.etf.nwt.userservice.dto.UserBatchCreateDto;
import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserResponseDto> getAllUsers() {
        return userService.getAllUsers();
    }

    @GetMapping("/{id}")
    public UserResponseDto getUserById(@PathVariable Long id) {
        return userService.getUserById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponseDto createUser(@Valid @RequestBody UserCreateDto dto) {
        return userService.createUser(dto);
    }

    @PutMapping("/{id}")
    public UserResponseDto updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateDto dto) {
        return userService.updateUser(id, dto);
    }

    @PatchMapping("/{id}/active")
    public UserResponseDto updateUserStatus(@PathVariable Long id, @Valid @RequestBody UserStatusUpdateDto dto) {
        return userService.updateUserStatus(id, dto);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
    }

    @GetMapping("/page")
    public Page<UserResponseDto> getUsersPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "userId") String sortBy,
            @RequestParam(defaultValue = "asc") String direction
    ) {
        return userService.getUsersPage(page, size, sortBy, direction);
    }

    @GetMapping("/search")
    public List<UserResponseDto> searchUsers(@RequestParam String keyword) {
        return userService.searchUsers(keyword);
    }

    @GetMapping("/active/{active}")
    public List<UserResponseDto> getUsersByActive(@PathVariable Boolean active) {
        return userService.getUsersByActive(active);
    }

    @GetMapping("/role/{roleId}")
    public List<UserResponseDto> getUsersByRole(@PathVariable Long roleId) {
        return userService.getUsersByRole(roleId);
    }

    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    public List<UserResponseDto> createUsersBatch(@Valid @RequestBody UserBatchCreateDto dto) {
        return userService.createUsersBatch(dto);
    }

    @PatchMapping("/role/{roleId}/deactivate")
    public List<UserResponseDto> deactivateUsersByRole(@PathVariable Long roleId) {
        return userService.deactivateUsersByRole(roleId);
    }

    @GetMapping("/health/ready")
    public Map<String, Object> ready() {
        long userCount = userService.getAllUsers().size();
        return Map.of(
                "status", "ready",
                "userCount", userCount,
                "timestamp", Instant.now().toString()
        );
    }
}