package com.taskmanager.repository;

import com.taskmanager.entity.Task;
import com.taskmanager.entity.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Integer> {

    List<Task> findByIsCompleted(Boolean isCompleted);

    List<Task> findByDueDate(LocalDateTime dueDate);

    List<Task> findByDueDateBetween(LocalDateTime start, LocalDateTime end);

    List<Task> findByTitleContainingIgnoreCase(String title);

    List<Task> findByStatus(TaskStatus status);

    @Query("SELECT t FROM Task t WHERE " +
           "(:isCompleted IS NULL OR t.isCompleted = :isCompleted) AND " +
           "(:title IS NULL OR LOWER(t.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
           "(:dueDateFrom IS NULL OR t.dueDate >= :dueDateFrom) AND " +
           "(:dueDateTo IS NULL OR t.dueDate <= :dueDateTo)")
    List<Task> searchTasks(@Param("isCompleted") Boolean isCompleted,
                           @Param("title") String title,
                           @Param("dueDateFrom") LocalDateTime dueDateFrom,
                           @Param("dueDateTo") LocalDateTime dueDateTo);
}
