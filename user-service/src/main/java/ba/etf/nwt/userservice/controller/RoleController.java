package ba.etf.nwt.userservice.controller;

import ba.etf.nwt.userservice.dto.RoleCreateDto;
import ba.etf.nwt.userservice.dto.RoleResponseDto;
import ba.etf.nwt.userservice.service.RoleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    public List<RoleResponseDto> getAllRoles() {
        return roleService.getAllRoles();
    }

    @GetMapping("/{id}")
    public RoleResponseDto getRoleById(@PathVariable Long id) {
        return roleService.getRoleById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RoleResponseDto createRole(@Valid @RequestBody RoleCreateDto dto) {
        return roleService.createRole(dto);
    }
}