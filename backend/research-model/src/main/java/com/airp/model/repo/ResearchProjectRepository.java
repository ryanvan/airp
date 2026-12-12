package com.airp.model.repo;

import com.airp.model.domain.ResearchProject;

import java.util.List;
import java.util.Optional;

public interface ResearchProjectRepository {

    ResearchProject insert(ResearchProject project);

    Optional<ResearchProject> findById(Long id);

    Optional<ResearchProject> findByPathHash(String pathHash);

    List<ResearchProject> page(long offset, long size);

    long count();

    ResearchProject update(ResearchProject project);

    boolean logicalDelete(Long id);
}
