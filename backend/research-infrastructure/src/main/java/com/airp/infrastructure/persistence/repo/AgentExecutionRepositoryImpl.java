package com.airp.infrastructure.persistence.repo;

import com.airp.infrastructure.persistence.entity.AgentExecutionEntity;
import com.airp.infrastructure.persistence.mapper.AgentExecutionMapper;
import com.airp.model.domain.AgentExecution;
import com.airp.model.enums.ExecutionStatus;
import com.airp.model.repo.AgentExecutionRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AgentExecutionRepositoryImpl implements AgentExecutionRepository {

    private final AgentExecutionMapper mapper;

    public AgentExecutionRepositoryImpl(AgentExecutionMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public AgentExecution insert(AgentExecution execution) {
        AgentExecutionEntity entity = PersistenceMapper.toEntity(execution);
        mapper.insert(entity);
        return PersistenceMapper.toDomain(entity);
    }

    @Override
    public Optional<AgentExecution> findByExecutionId(String executionId) {
        AgentExecutionEntity entity = mapper.selectOne(new LambdaQueryWrapper<AgentExecutionEntity>()
                .eq(AgentExecutionEntity::getExecutionId, executionId)
                .last("LIMIT 1"));
        return Optional.ofNullable(PersistenceMapper.toDomain(entity));
    }

    @Override
    public List<AgentExecution> findByTaskId(Long taskId) {
        return mapper.selectList(new LambdaQueryWrapper<AgentExecutionEntity>()
                        .eq(AgentExecutionEntity::getTaskId, taskId)
                        .orderByAsc(AgentExecutionEntity::getId))
                .stream()
                .map(PersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public int updateResult(String executionId,
                            ExecutionStatus expected,
                            ExecutionStatus next,
                            String outputContent,
                            String errorMessage,
                            Long processId,
                            String sessionId,
                            LocalDateTime startedAt,
                            LocalDateTime completedAt,
                            Long durationMs,
                            LocalDateTime updatedAt) {
        return mapper.updateResult(
                executionId,
                expected.name(),
                next.name(),
                outputContent,
                errorMessage,
                processId,
                sessionId,
                startedAt,
                completedAt,
                durationMs,
                updatedAt
        );
    }

    @Override
    public int failUnfinished(String reason, LocalDateTime completedAt) {
        return mapper.failUnfinished(reason, completedAt);
    }
}
