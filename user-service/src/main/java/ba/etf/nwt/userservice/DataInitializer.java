package ba.etf.nwt.userservice;

import ba.etf.nwt.userservice.entity.Role;
import ba.etf.nwt.userservice.entity.User;
import ba.etf.nwt.userservice.repository.RoleRepository;
import ba.etf.nwt.userservice.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(RoleRepository roleRepository, UserRepository userRepository) {
        return args -> {
            Map<String, Role> roles = new LinkedHashMap<>();
            roles.put("ADMIN", findOrCreateRole(roleRepository, "ADMIN"));
            roles.put("DEVELOPER", findOrCreateRole(roleRepository, "DEVELOPER"));
            roles.put("LEAD", findOrCreateRole(roleRepository, "LEAD"));
            roles.put("CLIENT", findOrCreateRole(roleRepository, "CLIENT"));

            seedUser(userRepository, roles.get("ADMIN"),
                    "Amina Admin", "amina@projectsync.ba", "admin123", true);

            seedUser(userRepository, roles.get("DEVELOPER"),
                    "Haris Developer", "haris@projectsync.ba", "haris123", true);

            seedUser(userRepository, roles.get("LEAD"),
                    "Lejla Lead", "lejla@projectsync.ba", "lejla123", true);

            seedUser(userRepository, roles.get("CLIENT"),
                    "Firma Alfa d.o.o.", "alfa@client.ba", "alfa123", true);

            seedUser(userRepository, roles.get("DEVELOPER"),
                    "Sara Developer", "sara@projectsync.ba", "sara123", true);

            seedUser(userRepository, roles.get("DEVELOPER"),
                    "Dino Developer", "dino@projectsync.ba", "dino123", true);

            seedUser(userRepository, roles.get("LEAD"),
                    "Emir Lead", "emir@projectsync.ba", "emir123", true);

            seedUser(userRepository, roles.get("CLIENT"),
                    "Firma Beta d.o.o.", "beta@client.ba", "beta123", true);
        };
    }

    private Role findOrCreateRole(RoleRepository roleRepository, String name) {
        return roleRepository.findByName(name)
                .orElseGet(() -> {
                    Role role = new Role();
                    role.setName(name);
                    return roleRepository.save(role);
                });
    }

    private void seedUser(UserRepository userRepository,
                          Role role,
                          String fullName,
                          String email,
                          String password,
                          boolean active) {
        User user = userRepository.findByEmail(email)
                .orElseGet(User::new);

        user.setRole(role);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(password);
        user.setActive(active);

        userRepository.save(user);
    }
}