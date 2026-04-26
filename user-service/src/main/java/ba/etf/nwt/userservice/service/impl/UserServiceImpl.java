package ba.etf.nwt.userservice.service.impl;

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
import ba.etf.nwt.userservice.service.UserService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;

    public UserServiceImpl(UserRepository userRepository, RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    public List<UserResponseDto> getAllUsers() {
        return userRepository.findAll()
                .stream()
                .map(this::mapToResponseDto)
                .toList();
    }

    @Override
    public UserResponseDto getUserById(Long id) {
        User user = userRepository.findByUserId(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        return mapToResponseDto(user);
    }

    @Override
    public UserResponseDto createUser(UserCreateDto dto) {
        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new DuplicateResourceException("User with email " + dto.getEmail() + " already exists");
        }

        Role role = roleRepository.findById(dto.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + dto.getRoleId()));

        User user = new User();
        user.setRole(role);
        user.setFullName(dto.getFullName());
        user.setEmail(dto.getEmail());
        user.setPassword(dto.getPassword());
        user.setActive(dto.getActive());

        User savedUser = userRepository.save(user);

        return mapToResponseDto(savedUser);
    }

    @Override
    public UserResponseDto updateUser(Long id, UserUpdateDto dto) {
        User existingUser = userRepository.findByUserId(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        if (!existingUser.getEmail().equals(dto.getEmail()) && userRepository.existsByEmail(dto.getEmail())) {
            throw new DuplicateResourceException("User with email " + dto.getEmail() + " already exists");
        }

        Role role = roleRepository.findById(dto.getRoleId())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + dto.getRoleId()));

        existingUser.setRole(role);
        existingUser.setFullName(dto.getFullName());
        existingUser.setEmail(dto.getEmail());
        existingUser.setPassword(dto.getPassword());
        existingUser.setActive(dto.getActive());

        User updatedUser = userRepository.save(existingUser);

        return mapToResponseDto(updatedUser);
    }

    @Override
    public UserResponseDto updateUserStatus(Long id, UserStatusUpdateDto dto) {
        User existingUser = userRepository.findByUserId(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        existingUser.setActive(dto.getActive());

        User updatedUser = userRepository.save(existingUser);

        return mapToResponseDto(updatedUser);
    }

    @Override
    public void deleteUser(Long id) {
        User existingUser = userRepository.findByUserId(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        userRepository.delete(existingUser);
    }

    private UserResponseDto mapToResponseDto(User user) {
        return new UserResponseDto(
                user.getUserId(),
                user.getRole().getRoleId(),
                user.getRole().getName(),
                user.getFullName(),
                user.getEmail(),
                user.getActive()
        );
    }
}