package ba.etf.nwt.projectservice.repository;

import ba.etf.nwt.projectservice.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {
}