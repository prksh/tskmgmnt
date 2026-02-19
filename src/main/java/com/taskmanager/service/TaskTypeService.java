package com.taskmanager.service;

import com.taskmanager.entity.TaskType;
import com.taskmanager.repository.TaskTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskTypeService {

    private final TaskTypeRepository taskTypeRepository;

    public TaskTypeService(TaskTypeRepository taskTypeRepository) {
        this.taskTypeRepository = taskTypeRepository;
    }

    @Transactional(readOnly = true)
    public List<TaskType> getAllTaskTypes() {
        return taskTypeRepository.findAll();
    }

    @Transactional
    public TaskType createTaskType(TaskType taskType) {
        return taskTypeRepository.save(taskType);
    }
}
