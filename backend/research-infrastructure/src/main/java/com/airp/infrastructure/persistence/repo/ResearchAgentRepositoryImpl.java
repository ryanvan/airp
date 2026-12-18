package com.airp.infrastructure.persistence.repo;

import com.airp.infrastructure.persistence.entity.ResearchAgentEntity;
import com.airp.infrastructure.persistence.mapper.ResearchAgentMapper;
import com.airp.model.domain.ResearchAgent;
import com.airp.model.enums.AgentType;
import com.airp.model.repo.ResearchAgentRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ResearchAgentRepositoryImpl implements ResearchAgentRepository {

    private final ResearchAgentMapper mapper;

    public ResearchAgentRepositoryImpl(ResearchAgentMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public Optional<ResearchAgent> findEnabledByType(AgentType agentType) {
        ResearchAgentEntity entity = mapper.selectOne(new LambdaQueryWrapper<ResearchAgentEntity>()
                .eq(ResearchAgentEntity::getAgentType, agentType.name())
                .eq(ResearchAgentEntity::getEnabled, 1)
                .last("LIMIT 1"));
        return Optional.ofNullable(PersistenceMapper.toDomain(entity));
    }

    @Override
    public List<ResearchAgent> list() {
        return mapper.selectList(new LambdaQueryWrapper<ResearchAgentEntity>()
                        .orderByAsc(ResearchAgentEntity::getId))
                .stream()
                .map(PersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public Optional<ResearchAgent> findById(long id) {
        return Optional.ofNullable(PersistenceMapper.toDomain(mapper.selectById(id)));
    }

    @Override
    public ResearchAgent save(ResearchAgent agent) {
        ResearchAgentEntity entity = mapper.selectById(agent.id());
        if (entity == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now();
        mapper.update(null, new LambdaUpdateWrapper<ResearchAgentEntity>()
                .eq(ResearchAgentEntity::getId, agent.id())
                .set(ResearchAgentEntity::getSystemPrompt, agent.systemPrompt())
                .set(ResearchAgentEntity::getModelProvider, agent.modelProvider() == null ? "" : agent.modelProvider())
                .set(ResearchAgentEntity::getModelName, agent.modelName() == null ? "" : agent.modelName())
                .set(ResearchAgentEntity::getEnabled, agent.enabled() ? 1 : 0)
                .set(ResearchAgentEntity::getMaxRetries, agent.maxRetries())
                .set(ResearchAgentEntity::getUseCustomPrompt, agent.useCustomPrompt() ? 1 : 0)
                .set(ResearchAgentEntity::getUpdatedAt, now)
                .setSql(agent.timeoutSeconds() == null
                        ? "timeout_seconds = NULL"
                        : "timeout_seconds = " + agent.timeoutSeconds()));
        return PersistenceMapper.toDomain(mapper.selectById(agent.id()));
    }
}
