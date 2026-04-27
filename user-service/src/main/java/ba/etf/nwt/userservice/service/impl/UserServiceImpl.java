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
import ba.etf.nwt.userservice.dto.UserBatchCreateDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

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
    @Override
    public Page<UserResponseDto> getUsersPage(int page, int size, String sortBy, String direction) {
        Sort sort = direction.equalsIgnoreCase("desc")
                ? Sort.by(sortBy).descending()
                : Sort.by(sortBy).ascending();

        return userRepository.findAll(PageRequest.of(page, size, sort))
                .map(this::mapToResponseDto);
    }

    @Override
    @Transactional
    public List<UserResponseDto> createUsersBatch(UserBatchCreateDto dto) {
        return dto.getUsers()
                .stream()
                .map(this::createUser)
                .toList();
    }

    @Override
    public List<UserResponseDto> searchUsers(String keyword) {
        return userRepository
                .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(keyword, keyword)
                .stream()
                .map(this::mapToResponseDto)
                .toList();
    }

    @Override
    public List<UserResponseDto> getUsersByActive(Boolean active) {
        return userRepository.findByActive(active)
                .stream()
                .map(this::mapToResponseDto)
                .toList();
    }

    @Override
    public List<UserResponseDto> getUsersByRole(Long roleId) {
        return userRepository.findByRole_RoleId(roleId)
                .stream()
                .map(this::mapToResponseDto)
                .toList();
    }

    @Override
    @Transactional
    public List<UserResponseDto> deactivateUsersByRole(Long roleId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found with id: " + roleId));

        List<User> users = userRepository.findByRole_RoleId(role.getRoleId());

        users.forEach(user -> user.setActive(false));

        return userRepository.saveAll(users)
                .stream()
                .map(this::mapToResponseDto)
                .toList();
    }
}