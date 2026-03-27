package ba.etf.nwt.projectservice;

import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.text.SimpleDateFormat;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initData(ProjectRepository projectRepository, TaskRepository taskRepository) {
        return args -> {
            if (projectRepository.count() == 0 && taskRepository.count() == 0) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");

                Project project = new Project();
                project.setName("MobileShop Platform");
                project.setClientId(4L);
                project.setOwnerUserId(2L);
                project.setBudget(15000.0);
                project.setDescription("Razvoj platforme za online narudzbe");
                project.setDeadline(sdf.parse("2026-06-30"));
                project.setProgressPercent(35.0);
                project.setStatus("IN_PROGRESS");
                project = projectRepository.save(project);

                Task task1 = new Task();
                task1.setTitle("Dizajn baze podataka");
                task1.setProjectId(project.getProjectId());
                task1.setAssignedUserId(2L);
                task1.setDeadline(sdf.parse("2026-04-05"));
                task1.setStatus("DONE");
                task1.setDescription("Kreirati pocetni model baze");
                task1.setPriority("HIGH");
                taskRepository.save(task1);

                Task task2 = new Task();
                task2.setTitle("Implementacija login modula");
                task2.setProjectId(project.getProjectId());
                task2.setAssignedUserId(3L);
                task2.setDeadline(sdf.parse("2026-04-10"));
                task2.setStatus("IN_PROGRESS");
                task2.setDescription("Backend i validacija prijave");
                task2.setPriority("HIGH");
                taskRepository.save(task2);

                Task task3 = new Task();
                task3.setTitle("Dashboard za klijenta");
                task3.setProjectId(project.getProjectId());
                task3.setAssignedUserId(3L);
                task3.setDeadline(sdf.parse("2026-04-18"));
                task3.setStatus("TODO");
                task3.setDescription("Prikaz statusa projekta i zadataka");
                task3.setPriority("MEDIUM");
                taskRepository.save(task3);
            }
        };
    }
}