package com.taskmanager.repository;

import com.taskmanager.entity.TaskType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TaskTypeRepository extends JpaRepository<TaskType, Integer> {

    Optional<TaskType> findByTaskTypeName(String taskTypeName);

    boolean existsByTaskTypeName(String taskTypeName);
}
