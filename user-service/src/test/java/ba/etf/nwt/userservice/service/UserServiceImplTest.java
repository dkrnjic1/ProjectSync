package ba.etf.nwt.userservice.service;

import ba.etf.nwt.userservice.dto.UserCreateDto;
import ba.etf.nwt.userservice.dto.UserResponseDto;
import ba.etf.nwt.userservice.dto.UserStatusUpdateDto;
import ba.etf.nwt.userservice.dto.UserUpdateDto;
import ba.etf.nwt.userservice.entity.Role;
import ba.etf.nwt.userservice.entity.User;
import ba.etf.nwt.userservice.exception.DuplicateResourceException;
import ba.etf.nwt.userservice.exception.ResourceNotFoundException;
import ba.etf.nwt.userservice.repository.RoleRepository;
import ba.etf.nwt.userservice.repository.UserRepository;
import ba.etf.nwt.userservice.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserServiceImplTest {

    private UserRepository userRepository;
    private RoleRepository roleRepository;
    private UserServiceImpl userService;

    @BeforeEach
    void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        roleRepository = Mockito.mock(RoleRepository.class);
        userService = new UserServiceImpl(userRepository, roleRepository);
    }

    @Test
    void getAllUsers_shouldReturnUsers() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        when(userRepository.findAll()).thenReturn(List.of(user));

        List<UserResponseDto> result = userService.getAllUsers();

        assertEquals(1, result.size());
        assertEquals("Amina Admin", result.get(0).getFullName());
    }

    @Test
    void getUserById_shouldReturnUser_whenExists() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        when(userRepository.findByUserId(1L)).thenReturn(Optional.of(user));

        UserResponseDto result = userService.getUserById(1L);

        assertEquals("Amina Admin", result.getFullName());
    }

    @Test
    void getUserById_shouldThrow_whenNotFound() {
        when(userRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.getUserById(1L));
    }

    @Test
    void createUser_shouldCreateUser_whenValid() {
        UserCreateDto dto = new UserCreateDto();
        dto.setRoleId(1L);
        dto.setFullName("Test User");
        dto.setEmail("test@projectsync.ba");
        dto.setPassword("test123");
        dto.setActive(true);

        Role role = new Role();
        role.setName("ADMIN");

        User savedUser = new User();
        savedUser.setRole(role);
        savedUser.setFullName("Test User");
        savedUser.setEmail("test@projectsync.ba");
        savedUser.setPassword("test123");
        savedUser.setActive(true);

        when(userRepository.existsByEmail(dto.getEmail())).thenReturn(false);
        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        UserResponseDto result = userService.createUser(dto);

        assertEquals("Test User", result.getFullName());
        assertEquals("test@projectsync.ba", result.getEmail());
    }

    @Test
    void createUser_shouldThrow_whenDuplicateEmail() {
        UserCreateDto dto = new UserCreateDto();
        dto.setRoleId(1L);
        dto.setFullName("Test User");
        dto.setEmail("test@projectsync.ba");
        dto.setPassword("test123");
        dto.setActive(true);

        when(userRepository.existsByEmail(dto.getEmail())).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> userService.createUser(dto));
    }

    @Test
    void createUser_shouldThrow_whenRoleNotFound() {
        UserCreateDto dto = new UserCreateDto();
        dto.setRoleId(999L);
        dto.setFullName("Test User");
        dto.setEmail("test@projectsync.ba");
        dto.setPassword("test123");
        dto.setActive(true);

        when(userRepository.existsByEmail(dto.getEmail())).thenReturn(false);
        when(roleRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> userService.createUser(dto));
    }

    @Test
    void updateUserStatus_shouldUpdateStatus() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        UserStatusUpdateDto dto = new UserStatusUpdateDto();
        dto.setActive(false);

        when(userRepository.findByUserId(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenReturn(user);

        UserResponseDto result = userService.updateUserStatus(1L, dto);

        assertFalse(result.getActive());
    }

    @Test
    void updateUser_shouldUpdateUser_whenValid() {
        Role oldRole = new Role();
        oldRole.setName("CLIENT");

        Role newRole = new Role();
        newRole.setName("ADMIN");

        User existingUser = new User();
        existingUser.setRole(oldRole);
        existingUser.setFullName("Old Name");
        existingUser.setEmail("old@projectsync.ba");
        existingUser.setPassword("oldpass123");
        existingUser.setActive(true);

        UserUpdateDto dto = new UserUpdateDto();
        dto.setRoleId(2L);
        dto.setFullName("New Name");
        dto.setEmail("new@projectsync.ba");
        dto.setPassword("newpass123");
        dto.setActive(false);

        when(userRepository.findByUserId(1L)).thenReturn(Optional.of(existingUser));
        when(userRepository.existsByEmail("new@projectsync.ba")).thenReturn(false);
        when(roleRepository.findById(2L)).thenReturn(Optional.of(newRole));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserResponseDto result = userService.updateUser(1L, dto);

        assertEquals("New Name", result.getFullName());
        assertEquals("new@projectsync.ba", result.getEmail());
        assertFalse(result.getActive());
        assertEquals("ADMIN", result.getRoleName());
    }

    @Test
    void deleteUser_shouldDelete_whenUserExists() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        when(userRepository.findByUserId(1L)).thenReturn(Optional.of(user));

        userService.deleteUser(1L);

        verify(userRepository, times(1)).delete(user);
    }

    @Test
    void searchUsers_shouldReturnMatchedUsers() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        when(userRepository.findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase("amina", "amina"))
                .thenReturn(List.of(user));

        List<UserResponseDto> result = userService.searchUsers("amina");

        assertEquals(1, result.size());
        assertEquals("Amina Admin", result.get(0).getFullName());
    }

    @Test
    void getUsersByActive_shouldReturnUsers() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        when(userRepository.findByActive(true)).thenReturn(List.of(user));

        List<UserResponseDto> result = userService.getUsersByActive(true);

        assertEquals(1, result.size());
        assertTrue(result.get(0).getActive());
    }

    @Test
    void deactivateUsersByRole_shouldDeactivateAllUsersWithRole() {
        Role role = new Role();
        role.setName("ADMIN");

        User user = new User();
        user.setRole(role);
        user.setFullName("Amina Admin");
        user.setEmail("amina@projectsync.ba");
        user.setPassword("admin123");
        user.setActive(true);

        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));
        when(userRepository.findByRole_RoleId(role.getRoleId())).thenReturn(List.of(user));
        when(userRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        List<UserResponseDto> result = userService.deactivateUsersByRole(1L);

        assertEquals(1, result.size());
        assertFalse(result.get(0).getActive());
    }
}