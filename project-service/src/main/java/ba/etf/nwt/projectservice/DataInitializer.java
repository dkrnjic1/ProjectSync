package ba.etf.nwt.projectservice;

import ba.etf.nwt.projectservice.entity.Project;
import ba.etf.nwt.projectservice.entity.Task;
import ba.etf.nwt.projectservice.entity.TaskDependency;
import ba.etf.nwt.projectservice.entity.UserCache;
import ba.etf.nwt.projectservice.repository.ProjectRepository;
import ba.etf.nwt.projectservice.repository.TaskDependencyRepository;
import ba.etf.nwt.projectservice.repository.TaskRepository;
import ba.etf.nwt.projectservice.repository.UserCacheRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final TaskDependencyRepository dependencyRepository;
    private final UserCacheRepository userCacheRepository;

    public DataInitializer(ProjectRepository projectRepository,
                           TaskRepository taskRepository,
                           TaskDependencyRepository dependencyRepository,
                           UserCacheRepository userCacheRepository) {
        this.projectRepository = projectRepository;
        this.taskRepository = taskRepository;
        this.dependencyRepository = dependencyRepository;
        this.userCacheRepository = userCacheRepository;
    }

    @Override
    public void run(String... args) throws Exception {
        seedUserCache();

        if (projectRepository.count() > 0 || taskRepository.count() > 0) {
            return;
        }

        Project mobileShop = createProject(
                "MobileShop Platform",
                4L,
                3L,
                12000.0,
                "E-commerce platform for Firma Alfa: product catalog, cart, payments, invoices and deployment dashboard.",
                date("2026-06-30"),
                "ACTIVE"
        );

        Project analytics = createProject(
                "Alfa Analytics Dashboard",
                4L,
                3L,
                8500.0,
                "Internal reporting dashboard for sales metrics, invoice visibility and project performance tracking.",
                date("2026-07-20"),
                "ACTIVE"
        );

        Project supportPortal = createProject(
                "Beta Support Portal Revamp",
                8L,
                7L,
                6400.0,
                "Completed redesign of Firma Beta support portal with ticket overview, knowledge base and client notifications.",
                date("2026-04-30"),
                "COMPLETED"
        );

        Task architecture = createTask(
                mobileShop,
                "Define backend architecture",
                2L,
                date("2026-04-05"),
                "DONE",
                "Set up Spring Boot service structure, gateway routing and service registry registration.",
                "HIGH"
        );

        Task catalogApi = createTask(
                mobileShop,
                "Implement product catalog API",
                2L,
                date("2026-05-24"),
                "IN_PROGRESS",
                "Create product endpoints, validation rules and catalog search support.",
                "HIGH"
        );

        Task cartUi = createTask(
                mobileShop,
                "Build shopping cart UI",
                5L,
                date("2026-05-28"),
                "TODO",
                "Create cart page, item quantity controls and checkout preparation screen.",
                "MEDIUM"
        );

        Task invoiceModule = createTask(
                mobileShop,
                "Connect invoice module",
                6L,
                date("2026-05-10"),
                "DONE",
                "Connect billing-service invoice overview with project and time-entry data.",
                "HIGH"
        );

        Task paymentIntegration = createTask(
                mobileShop,
                "Prepare payment integration",
                2L,
                date("2026-06-05"),
                "BLOCKED",
                "Waiting for final client payment-provider credentials before implementation can continue.",
                "HIGH"
        );

        Task qaChecklist = createTask(
                mobileShop,
                "Finish QA deployment checklist",
                5L,
                date("2026-05-12"),
                "TODO",
                "Verify responsive layout, smoke tests and environment variable documentation before release.",
                "MEDIUM"
        );

        Task analyticsWireframes = createTask(
                analytics,
                "Create analytics wireframes",
                5L,
                date("2026-05-08"),
                "DONE",
                "Prepare dashboard layout for sales charts, filters and invoice summary cards.",
                "MEDIUM"
        );

        Task analyticsApi = createTask(
                analytics,
                "Expose reporting API endpoints",
                2L,
                date("2026-06-02"),
                "IN_PROGRESS",
                "Implement monthly revenue, project progress and user workload endpoints.",
                "HIGH"
        );

        Task exportModule = createTask(
                analytics,
                "Implement CSV export",
                6L,
                date("2026-06-12"),
                "TODO",
                "Allow lead users to export filtered reports for client review meetings.",
                "LOW"
        );

        Task portalUx = createTask(
                supportPortal,
                "Redesign support portal UX",
                6L,
                date("2026-04-10"),
                "DONE",
                "Create new support portal layout, sidebar navigation and ticket details view.",
                "HIGH"
        );

        Task knowledgeBase = createTask(
                supportPortal,
                "Migrate knowledge base articles",
                2L,
                date("2026-04-18"),
                "DONE",
                "Move existing articles into the new knowledge base structure and clean duplicate content.",
                "MEDIUM"
        );

        Task betaAcceptance = createTask(
                supportPortal,
                "Client acceptance testing",
                6L,
                date("2026-04-25"),
                "DONE",
                "Run final acceptance testing session with Firma Beta and close reported issues.",
                "HIGH"
        );

        createDependency(catalogApi, architecture);
        createDependency(cartUi, catalogApi);
        createDependency(paymentIntegration, catalogApi);
        createDependency(qaChecklist, cartUi);
        createDependency(analyticsApi, analyticsWireframes);
        createDependency(exportModule, analyticsApi);
        createDependency(betaAcceptance, portalUx);
        createDependency(betaAcceptance, knowledgeBase);

        recalculateProgress(List.of(mobileShop, analytics, supportPortal));
    }

    private void seedUserCache() {
        saveUserCache(1L, "Amina Admin", "amina@projectsync.ba", true);
        saveUserCache(2L, "Haris Developer", "haris@projectsync.ba", true);
        saveUserCache(3L, "Lejla Lead", "lejla@projectsync.ba", true);
        saveUserCache(4L, "Firma Alfa d.o.o.", "alfa@client.ba", true);
        saveUserCache(5L, "Sara Developer", "sara@projectsync.ba", true);
        saveUserCache(6L, "Dino Developer", "dino@projectsync.ba", true);
        saveUserCache(7L, "Emir Lead", "emir@projectsync.ba", true);
        saveUserCache(8L, "Firma Beta d.o.o.", "beta@client.ba", true);
    }

    private void saveUserCache(Long userId, String fullName, String email, Boolean active) {
        UserCache cache = userCacheRepository.findByUserId(userId)
                .orElseGet(UserCache::new);

        cache.setUserId(userId);
        cache.setFullName(fullName);
        cache.setEmail(email);
        cache.setActive(active);

        userCacheRepository.save(cache);
    }

    private Project createProject(String name,
                                  Long clientId,
                                  Long ownerUserId,
                                  Double budget,
                                  String description,
                                  Date deadline,
                                  String status) {
        Project project = new Project();
        project.setName(name);
        project.setClientId(clientId);
        project.setOwnerUserId(ownerUserId);
        project.setBudget(budget);
        project.setDescription(description);
        project.setDeadline(deadline);
        project.setProgressPercent(0.0);
        project.setStatus(status);
        return projectRepository.save(project);
    }

    private Task createTask(Project project,
                            String title,
                            Long assignedUserId,
                            Date deadline,
                            String status,
                            String description,
                            String priority) {
        Task task = new Task();
        task.setTitle(title);
        task.setProjectId(project.getProjectId());
        task.setAssignedUserId(assignedUserId);
        task.setDeadline(deadline);
        task.setStatus(status);
        task.setDescription(description);
        task.setPriority(priority);
        return taskRepository.save(task);
    }

    private void createDependency(Task task, Task dependsOnTask) {
        TaskDependency dependency = new TaskDependency();
        dependency.setTaskId(task.getTaskId());
        dependency.setDependsOnTaskId(dependsOnTask.getTaskId());
        dependencyRepository.save(dependency);
    }

    private void recalculateProgress(List<Project> projects) {
        for (Project project : projects) {
            List<Task> tasks = taskRepository.findByProjectId(project.getProjectId());
            long doneCount = tasks.stream()
                    .filter(task -> "DONE".equalsIgnoreCase(task.getStatus()))
                    .count();

            double progress = tasks.isEmpty() ? 0.0 : ((double) doneCount / tasks.size()) * 100.0;
            project.setProgressPercent(progress);
            projectRepository.save(project);
        }
    }

    private Date date(String value) throws ParseException {
        return new SimpleDateFormat("yyyy-MM-dd").parse(value);
    }
}