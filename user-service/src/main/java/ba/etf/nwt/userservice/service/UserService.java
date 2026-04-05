package ba.etf.nwt.userservice.service;

import ba.etf.nwt.userservice.dto.UserCreateDto;
import ba.etf.nwt.userservice.dto.UserResponseDto;
import ba.etf.nwt.userservice.dto.UserStatusUpdateDto;
import ba.etf.nwt.userservice.dto.UserUpdateDto;

import java.util.List;

public interface UserService {

    List<UserResponseDto> getAllUsers();

    UserResponseDto getUserById(Long id);

    UserResponseDto createUser(UserCreateDto dto);

    UserResponseDto updateUser(Long id, UserUpdateDto dto);

    UserResponseDto updateUserStatus(Long id, UserStatusUpdateDto dto);

    void deleteUser(Long id);
}