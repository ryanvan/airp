package com.airp.infrastructure.persistence.repo;

import com.airp.infrastructure.persistence.entity.ResearchAgentEntity;
import com.airp.infrastructure.persistence.mapper.ResearchAgentMapper;
import com.airp.model.domain.ResearchAgent;
import com.airp.model.enums.AgentType;
import com.airp.model.repo.ResearchAgentRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Repository;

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
}
