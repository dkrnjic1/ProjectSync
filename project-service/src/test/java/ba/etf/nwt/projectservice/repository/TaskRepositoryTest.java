package ba.etf.nwt.projectservice.repository;

import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import ba.etf.nwt.projectservice.entity.Task;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;


import java.util.Calendar;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TaskRepositoryTest {

    @Autowired
    private TaskRepository taskRepository;

    private Date past() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DATE, -5);
        return c.getTime();
    }

    private Date future() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DATE, 5);
        return c.getTime();
    }

    private Task create(String status, Date deadline) {
        Task t = new Task();
        t.setTitle("Task");
        t.setProjectId(1L);
        t.setAssignedUserId(1L);
        t.setStatus(status);
        t.setPriority("HIGH");
        t.setDeadline(deadline);
        return taskRepository.save(t);
    }

    @Test
    void findOverdueTasks_shouldReturnOnlyLateNonDone() {
        create("TODO", past());
        create("IN_PROGRESS", past());
        create("DONE", past());
        create("TODO", future());

        List<Task> result = taskRepository.findOverdueTasks();

        assertThat(result).hasSize(2);
        assertThat(result).allMatch(t -> !t.getStatus().equals("DONE"));
    }

    @Test
    void findAllCompletedTasks_shouldReturnOnlyDone() {
        create("DONE", future());
        create("TODO", future());

        List<Task> result = taskRepository.findAllCompletedTasks();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStatus()).isEqualTo("DONE");
    }

    @Test
    void findByProjectIdAndStatus_shouldFilterCorrectly() {
        Task t1 = create("DONE", future());
        t1.setProjectId(1L);

        Task t2 = create("DONE", future());
        t2.setProjectId(2L);

        List<Task> result = taskRepository.findByProjectIdAndStatus(1L, "DONE");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getProjectId()).isEqualTo(1L);
    }
}