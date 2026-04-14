package ba.etf.nwt.userservice.service;

import ba.etf.nwt.userservice.dto.RoleCreateDto;
import ba.etf.nwt.userservice.dto.RoleResponseDto;
import ba.etf.nwt.userservice.entity.Role;
import ba.etf.nwt.userservice.exception.DuplicateResourceException;
import ba.etf.nwt.userservice.exception.ResourceNotFoundException;
import ba.etf.nwt.userservice.repository.RoleRepository;
import ba.etf.nwt.userservice.service.impl.RoleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoleServiceImplTest {

    private RoleRepository roleRepository;
    private RoleServiceImpl roleService;

    @BeforeEach
    void setUp() {
        roleRepository = Mockito.mock(RoleRepository.class);
        roleService = new RoleServiceImpl(roleRepository);
    }

    @Test
    void getAllRoles_shouldReturnAllRoles() {
        Role role1 = new Role();
        role1.setName("ADMIN");

        Role role2 = new Role();
        role2.setName("CLIENT");

        when(roleRepository.findAll()).thenReturn(List.of(role1, role2));

        List<RoleResponseDto> result = roleService.getAllRoles();

        assertEquals(2, result.size());
        assertEquals("ADMIN", result.get(0).getName());
        assertEquals("CLIENT", result.get(1).getName());
    }

    @Test
    void getRoleById_shouldReturnRole_whenExists() {
        Role role = new Role();
        role.setName("ADMIN");

        when(roleRepository.findById(1L)).thenReturn(Optional.of(role));

        RoleResponseDto result = roleService.getRoleById(1L);

        assertEquals("ADMIN", result.getName());
    }

    @Test
    void getRoleById_shouldThrow_whenNotFound() {
        when(roleRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> roleService.getRoleById(1L));
    }

    @Test
    void createRole_shouldCreateRole_whenValid() {
        RoleCreateDto dto = new RoleCreateDto();
        dto.setName("NEW_ROLE");

        Role savedRole = new Role();
        savedRole.setName("NEW_ROLE");

        when(roleRepository.existsByName("NEW_ROLE")).thenReturn(false);
        when(roleRepository.save(any(Role.class))).thenReturn(savedRole);

        RoleResponseDto result = roleService.createRole(dto);

        assertEquals("NEW_ROLE", result.getName());
    }

    @Test
    void createRole_shouldThrow_whenDuplicateName() {
        RoleCreateDto dto = new RoleCreateDto();
        dto.setName("ADMIN");

        when(roleRepository.existsByName("ADMIN")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> roleService.createRole(dto));
    }
}