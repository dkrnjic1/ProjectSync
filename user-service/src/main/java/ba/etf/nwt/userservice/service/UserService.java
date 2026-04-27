package ba.etf.nwt.userservice.service;

import ba.etf.nwt.userservice.dto.UserBatchCreateDto;
import ba.etf.nwt.userservice.dto.UserCreateDto;
import ba.etf.nwt.userservice.dto.UserResponseDto;
import ba.etf.nwt.userservice.dto.UserStatusUpdateDto;
import ba.etf.nwt.userservice.dto.UserUpdateDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface UserService {

    List<UserResponseDto> getAllUsers();

    Page<UserResponseDto> getUsersPage(int page, int size, String sortBy, String direction);

    UserResponseDto getUserById(Long id);

    UserResponseDto createUser(UserCreateDto dto);

    List<UserResponseDto> createUsersBatch(UserBatchCreateDto dto);

    UserResponseDto updateUser(Long id, UserUpdateDto dto);

    UserResponseDto updateUserStatus(Long id, UserStatusUpdateDto dto);

    List<UserResponseDto> searchUsers(String keyword);

    List<UserResponseDto> getUsersByActive(Boolean active);

    List<UserResponseDto> getUsersByRole(Long roleId);

    List<UserResponseDto> deactivateUsersByRole(Long roleId);

    void deleteUser(Long id);
}