package ba.etf.nwt.userservice.service;

import ba.etf.nwt.userservice.dto.RoleCreateDto;
import ba.etf.nwt.userservice.dto.RoleResponseDto;

import java.util.List;

public interface RoleService {

    List<RoleResponseDto> getAllRoles();

    RoleResponseDto getRoleById(Long id);

    RoleResponseDto createRole(RoleCreateDto dto);
}