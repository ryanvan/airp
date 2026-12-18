package com.airp.infrastructure.persistence.repo;

import com.airp.infrastructure.persistence.entity.AgentExecutionEntity;
import com.airp.infrastructure.persistence.entity.ResearchAgentEntity;
import com.airp.infrastructure.persistence.entity.ResearchProjectEntity;
import com.airp.infrastructure.persistence.entity.ResearchTaskEntity;
import com.airp.model.domain.AgentExecution;
import com.airp.model.domain.ResearchAgent;
import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.AgentType;
import com.airp.model.enums.ExecutionStatus;
import com.airp.model.enums.ProjectStatus;
import com.airp.model.enums.TaskStatus;

final class PersistenceMapper {

    private PersistenceMapper() {
    }

    static ResearchProjectEntity toEntity(ResearchProject project) {
        ResearchProjectEntity entity = new ResearchProjectEntity();
        entity.setId(project.id());
        entity.setProjectName(project.projectName());
        entity.setProjectPath(project.projectPath());
        entity.setPathHash(project.pathHash());
        entity.setProjectDescription(project.projectDescription());
        entity.setProjectStatus(project.projectStatus().name());
        entity.setCreatedAt(project.createdAt());
        entity.setUpdatedAt(project.updatedAt());
        entity.setDeleted(project.deleted());
        entity.setVersion(project.version());
        return entity;
    }

    static ResearchProject toDomain(ResearchProjectEntity entity) {
        if (entity == null) {
            return null;
        }
        return new ResearchProject(
                entity.getId(),
                entity.getProjectName(),
                entity.getProjectPath(),
                entity.getPathHash(),
                entity.getProjectDescription(),
                ProjectStatus.valueOf(entity.getProjectStatus()),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getDeleted() == null ? 0 : entity.getDeleted(),
                entity.getVersion() == null ? 0 : entity.getVersion()
        );
    }

    static ResearchTaskEntity toEntity(ResearchTask task) {
        ResearchTaskEntity entity = new ResearchTaskEntity();
        entity.setId(task.id());
        entity.setProjectId(task.projectId());
        entity.setTaskName(task.taskName());
        entity.setTaskQuestion(task.taskQuestion());
        entity.setTaskStatus(task.taskStatus().name());
        entity.setPriority(task.priority());
        entity.setAgentType(task.agentType().name());
        entity.setTimeoutSeconds(task.timeoutSeconds());
        entity.setErrorMessage(task.errorMessage());
        entity.setStartedAt(task.startedAt());
        entity.setCompletedAt(task.completedAt());
        entity.setCreatedAt(task.createdAt());
        entity.setUpdatedAt(task.updatedAt());
        entity.setVersion(task.version());
        return entity;
    }

    static ResearchTask toDomain(ResearchTaskEntity entity) {
        if (entity == null) {
            return null;
        }
        return new ResearchTask(
                entity.getId(),
                entity.getProjectId(),
                entity.getTaskName(),
                entity.getTaskQuestion(),
                TaskStatus.valueOf(entity.getTaskStatus()),
                entity.getPriority() == null ? 0 : entity.getPriority(),
                AgentType.valueOf(entity.getAgentType()),
                entity.getTimeoutSeconds() == null ? 0 : entity.getTimeoutSeconds(),
                entity.getErrorMessage(),
                entity.getStartedAt(),
                entity.getCompletedAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion() == null ? 0 : entity.getVersion()
        );
    }

    static ResearchAgent toDomain(ResearchAgentEntity entity) {
        if (entity == null) {
            return null;
        }
        return new ResearchAgent(
                entity.getId(),
                entity.getAgentCode(),
                entity.getAgentName(),
                AgentType.valueOf(entity.getAgentType()),
                entity.getSystemPrompt(),
                entity.getModelProvider(),
                entity.getModelName(),
                entity.getEnabled() != null && entity.getEnabled() == 1,
                entity.getTimeoutSeconds(),
                entity.getMaxRetries() == null ? 0 : entity.getMaxRetries(),
                entity.getUseCustomPrompt() != null && entity.getUseCustomPrompt() == 1,
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }

    static AgentExecutionEntity toEntity(AgentExecution execution) {
        AgentExecutionEntity entity = new AgentExecutionEntity();
        entity.setId(execution.id());
        entity.setTaskId(execution.taskId());
        entity.setAgentId(execution.agentId());
        entity.setExecutionId(execution.executionId());
        entity.setProcessId(execution.processId());
        entity.setSessionId(execution.sessionId());
        entity.setExecutionStatus(execution.executionStatus().name());
        entity.setInputContent(execution.inputContent());
        entity.setOutputContent(execution.outputContent());
        entity.setErrorMessage(execution.errorMessage());
        entity.setStartedAt(execution.startedAt());
        entity.setCompletedAt(execution.completedAt());
        entity.setDurationMs(execution.durationMs());
        entity.setCreatedAt(execution.createdAt());
        entity.setUpdatedAt(execution.updatedAt());
        return entity;
    }

    static AgentExecution toDomain(AgentExecutionEntity entity) {
        if (entity == null) {
            return null;
        }
        return new AgentExecution(
                entity.getId(),
                entity.getTaskId(),
                entity.getAgentId(),
                entity.getExecutionId(),
                entity.getProcessId(),
                entity.getSessionId(),
                ExecutionStatus.valueOf(entity.getExecutionStatus()),
                entity.getInputContent(),
                entity.getOutputContent(),
                entity.getErrorMessage(),
                entity.getStartedAt(),
                entity.getCompletedAt(),
                entity.getDurationMs(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
