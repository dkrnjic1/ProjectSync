package ba.etf.nwt.projectservice;

import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.entity.TaskDependency;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskDependencyRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final TaskDependencyRepository dependencyRepository;

    public DataInitializer(ProjectRepository projectRepository,
                           TaskRepository taskRepository,
                           TaskDependencyRepository dependencyRepository) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.dependencyRepository = dependencyRepository;
    }

    @Override
    public void run(String... args) {

        if (projectRepository.count() > 0) {
            return;
        }

        Project project = new Project();
        project.setName("Demo Project");
        project.setClientId(100L);
        project.setOwnerUserId(1L);
        project.setBudget(5000.0);
        project.setDescription("Demo project description");
        project.setDeadline(new Date());
        project.setProgressPercent(0.0);
        project.setStatus("ACTIVE");

        project = projectRepository.save(project);

        Task task1 = new Task();
        task1.setTitle("Setup backend");
        task1.setProjectId(project.getProjectId());
        task1.setAssignedUserId(2L);
        task1.setDeadline(new Date());
        task1.setStatus("TODO");
        task1.setDescription("Initialize Spring Boot");
        task1.setPriority("HIGH");

        task1 = taskRepository.save(task1);

        Task task2 = new Task();
        task2.setTitle("Create database schema");
        task2.setProjectId(project.getProjectId());
        task2.setAssignedUserId(3L);
        task2.setDeadline(new Date());
        task2.setStatus("TODO");
        task2.setDescription("Create tables and relations");
        task2.setPriority("MEDIUM");

        task2 = taskRepository.save(task2);

        TaskDependency dep = new TaskDependency();
        dep.setTaskId(task2.getTaskId());
        dep.setDependsOnTaskId(task1.getTaskId());

        dependencyRepository.save(dep);

        Task task3 = new Task();
        task3.setTitle("Old overdue task");
        task3.setProjectId(project.getProjectId());
        task3.setAssignedUserId(2L);


        task3.setDeadline(new Date(System.currentTimeMillis() - 86400000L * 5));
        task3.setStatus("TODO");
        task3.setDescription("This task is late");
        task3.setPriority("LOW");

        taskRepository.save(task3);
    }
}