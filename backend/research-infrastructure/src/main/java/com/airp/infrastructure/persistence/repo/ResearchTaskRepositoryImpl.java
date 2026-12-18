package com.airp.infrastructure.persistence.repo;

import com.airp.infrastructure.persistence.entity.ResearchTaskEntity;
import com.airp.infrastructure.persistence.mapper.ResearchTaskMapper;
import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.ResearchTaskRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * @author ryanvan
 */
@Repository
public class ResearchTaskRepositoryImpl implements ResearchTaskRepository {

    private final ResearchTaskMapper mapper;

    public ResearchTaskRepositoryImpl(ResearchTaskMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public ResearchTask insert(ResearchTask task) {
        ResearchTaskEntity entity = PersistenceMapper.toEntity(task);
        mapper.insert(entity);
        return PersistenceMapper.toDomain(entity);
    }

    @Override
    public void updateTimeout(long id, int timeoutSeconds) {
        mapper.update(null, new LambdaUpdateWrapper<ResearchTaskEntity>()
            .eq(ResearchTaskEntity::getId, id)
            .set(ResearchTaskEntity::getTimeoutSeconds, timeoutSeconds)
            .set(ResearchTaskEntity::getUpdatedAt, LocalDateTime.now()));
    }

    @Override
    public Optional<ResearchTask> findById(Long id) {
        return Optional.ofNullable(PersistenceMapper.toDomain(mapper.selectById(id)));
    }

    @Override
    public List<ResearchTask> page(Long projectId, long offset, long size) {
        LambdaQueryWrapper<ResearchTaskEntity> wrapper = new LambdaQueryWrapper<ResearchTaskEntity>()
                .orderByDesc(ResearchTaskEntity::getId);
        if (projectId != null) {
            wrapper.eq(ResearchTaskEntity::getProjectId, projectId);
        }
        wrapper.last("LIMIT " + clampSize(size) + " OFFSET " + clampOffset(offset));
        return mapper.selectList(wrapper).stream().map(PersistenceMapper::toDomain).toList();
    }

    @Override
    public long count(Long projectId) {
        LambdaQueryWrapper<ResearchTaskEntity> wrapper = new LambdaQueryWrapper<>();
        if (projectId != null) {
            wrapper.eq(ResearchTaskEntity::getProjectId, projectId);
        }
        return mapper.selectCount(wrapper);
    }

    @Override
    public int compareAndSet(Long id,
                             TaskStatus expected,
                             TaskStatus next,
                             String errorMessage,
                             boolean setError,
                             LocalDateTime startedAt,
                             boolean setStartedAt,
                             LocalDateTime completedAt,
                             boolean setCompletedAt,
                             LocalDateTime updatedAt) {
        return mapper.compareAndSet(
                id,
                expected.name(),
                next.name(),
                errorMessage,
                setError ? 1 : 0,
                startedAt,
                setStartedAt ? 1 : 0,
                completedAt,
                setCompletedAt ? 1 : 0,
                updatedAt
        );
    }

    @Override
    public int failUnfinished(String reason, LocalDateTime completedAt) {
        return mapper.failUnfinished(reason, completedAt);
    }

    @Override
    public boolean delete(long id) {
        return mapper.deleteById(id) == 1;
    }

    private static long clampSize(long size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private static long clampOffset(long offset) {
        return Math.max(offset, 0);
    }
}
