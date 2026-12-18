package com.airp.model.repo;

import com.airp.model.domain.ResearchAgent;
import com.airp.model.enums.AgentType;

import java.util.List;
import java.util.Optional;

public interface ResearchAgentRepository {

    Optional<ResearchAgent> findEnabledByType(AgentType agentType);

    List<ResearchAgent> list();

    Optional<ResearchAgent> findById(long id);

    ResearchAgent save(ResearchAgent agent);
}
