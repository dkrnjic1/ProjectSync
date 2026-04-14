package ba.etf.nwt.userservice.service.impl;

import ba.etf.nwt.userservice.dto.RoleCreateDto;
import ba.etf.nwt.userservice.dto.RoleResponseDto;
import ba.etf.nwt.userservice.entity.Role;
import ba.etf.nwt.userservice.exception.DuplicateResourceException;
import ba.etf.nwt.userservice.exception.ResourceNotFoundException;
import ba.etf.nwt.userservice.repository.RoleRepository;
import ba.etf.nwt.userservice.service.RoleService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;

    public RoleServiceImpl(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public List<RoleResponseDto> getAllRoles() {
        return roleRepository.findAll()
                .stream()
                .map(this::mapToResponseDto)
                .toList();
    }

    @Override
    public RoleResponseDto getRoleById(Long id) {
        Role role = roleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + id));

        return mapToResponseDto(role);
    }

    @Override
    public RoleResponseDto createRole(RoleCreateDto dto) {
        if (roleRepository.existsByName(dto.getName())) {
            throw new DuplicateResourceException("Role with name " + dto.getName() + " already exists");
        }

        Role role = new Role();
        role.setName(dto.getName());

        Role savedRole = roleRepository.save(role);

        return mapToResponseDto(savedRole);
    }

    private RoleResponseDto mapToResponseDto(Role role) {
        return new RoleResponseDto(
                role.getRoleId(),
                role.getName()
        );
    }
}