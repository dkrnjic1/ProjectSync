package ba.etf.nwt.userservice;

import ba.etf.nwt.userservice.entity.Role;
import ba.etf.nwt.userservice.entity.User;
import ba.etf.nwt.userservice.repository.RoleRepository;
import ba.etf.nwt.userservice.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(RoleRepository roleRepository, UserRepository userRepository) {
        return args -> {
            if (roleRepository.count() == 0 && userRepository.count() == 0) {

                Role adminRole = new Role();
                adminRole.setName("ADMIN");
                adminRole = roleRepository.save(adminRole);

                Role contributorRole = new Role();
                contributorRole.setName("CONTRIBUTOR");
                contributorRole = roleRepository.save(contributorRole);

                Role clientRole = new Role();
                clientRole.setName("CLIENT");
                clientRole = roleRepository.save(clientRole);

                User admin = new User();
                admin.setRole(adminRole);
                admin.setFullName("Amina Admin");
                admin.setEmail("amina@projectsync.ba");
                admin.setPassword("admin123");
                admin.setActive(true);
                userRepository.save(admin);

                User haris = new User();
                haris.setRole(contributorRole);
                haris.setFullName("Haris Contributor");
                haris.setEmail("haris@projectsync.ba");
                haris.setPassword("haris123");
                haris.setActive(true);
                userRepository.save(haris);

                User lejla = new User();
                lejla.setRole(contributorRole);
                lejla.setFullName("Lejla Contributor");
                lejla.setEmail("lejla@projectsync.ba");
                lejla.setPassword("lejla123");
                lejla.setActive(true);
                userRepository.save(lejla);

                User alfa = new User();
                alfa.setRole(clientRole);
                alfa.setFullName("Firma Alfa d.o.o.");
                alfa.setEmail("alfa@client.ba");
                alfa.setPassword("alfa123");
                alfa.setActive(true);
                userRepository.save(alfa);
            }
        };
    }
}