package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Project;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class ProjectRepositoryTest {

    @Autowired
    private ProjectRepository projectRepository;

    private Project createProject(String name, String status, double progress) {
        Project p = new Project();
        p.setName(name);
        p.setStatus(status);
        p.setProgressPercent(progress);
        p.setClientId(1L);
        p.setOwnerUserId(1L);
        p.setBudget(1000.0);
        p.setDeadline(new Date());
        return projectRepository.save(p);
    }

    @Test
    void findAllActiveProjects_shouldReturnOnlyActive() {
        createProject("P1", "ACTIVE", 20);
        createProject("P2", "DONE", 100);

        List<Project> result = projectRepository.findAllActiveProjects();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo("ACTIVE");
    }

    @Test
    void findCompletedProjects_shouldReturnOnlyCompleted() {
        createProject("P1", "ACTIVE", 100);
        createProject("P2", "ACTIVE", 80);

        List<Project> result = projectRepository.findCompletedProjects();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProgressPercent()).isEqualTo(100);
    }

    @Test
    void searchByName_shouldBeCaseInsensitive() {
        createProject("Alpha Project", "ACTIVE", 0);
        createProject("Beta", "ACTIVE", 0);

        List<Project> result = projectRepository.searchByName("alpha");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName())
                .containsIgnoringCase("alpha");
    }
}