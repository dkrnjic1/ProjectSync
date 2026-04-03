package ba.etf.nwt.projectservice.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "task_dependency",
        uniqueConstraints = @UniqueConstraint(columnNames = {"task_id", "depends_on_task_id"})
)
public class TaskDependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "dependency_id")
    private Long dependencyId;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "depends_on_task_id", nullable = false)
    private Long dependsOnTaskId;

    public TaskDependency() {
    }

    public Long getDependencyId() {
        return dependencyId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getDependsOnTaskId() {
        return dependsOnTaskId;
    }

    public void setDependencyId(Long dependencyId) {
        this.dependencyId = dependencyId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public void setDependsOnTaskId(Long dependsOnTaskId) {
        this.dependsOnTaskId = dependsOnTaskId;
    }
}