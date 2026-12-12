package com.airp.infrastructure.persistence.repo;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import com.airp.infrastructure.persistence.entity.ResearchProjectEntity;
import com.airp.infrastructure.persistence.mapper.ResearchProjectMapper;
import com.airp.model.domain.ResearchProject;
import com.airp.model.repo.ResearchProjectRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ResearchProjectRepositoryImpl implements ResearchProjectRepository {

    private final ResearchProjectMapper mapper;

    public ResearchProjectRepositoryImpl(ResearchProjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public ResearchProject insert(ResearchProject project) {
        ResearchProjectEntity entity = PersistenceMapper.toEntity(project);
        try {
            mapper.insert(entity);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该项目路径已注册");
        }
        return PersistenceMapper.toDomain(entity);
    }

    @Override
    public Optional<ResearchProject> findById(Long id) {
        return Optional.ofNullable(PersistenceMapper.toDomain(mapper.selectById(id)));
    }

    @Override
    public Optional<ResearchProject> findByPathHash(String pathHash) {
        ResearchProjectEntity entity = mapper.selectOne(new LambdaQueryWrapper<ResearchProjectEntity>()
                .eq(ResearchProjectEntity::getPathHash, pathHash)
                .last("LIMIT 1"));
        return Optional.ofNullable(PersistenceMapper.toDomain(entity));
    }

    @Override
    public List<ResearchProject> page(long offset, long size) {
        return mapper.selectList(new LambdaQueryWrapper<ResearchProjectEntity>()
                        .orderByDesc(ResearchProjectEntity::getId)
                        .last("LIMIT " + clampSize(size) + " OFFSET " + clampOffset(offset)))
                .stream()
                .map(PersistenceMapper::toDomain)
                .toList();
    }

    @Override
    public long count() {
        return mapper.selectCount(new LambdaQueryWrapper<>());
    }

    @Override
    public ResearchProject update(ResearchProject project) {
        ResearchProjectEntity entity = PersistenceMapper.toEntity(project);
        try {
            int updated = mapper.updateById(entity);
            if (updated != 1) {
                throw new BusinessException(ErrorCode.CONFLICT, "项目已被其他操作更新，请重新读取");
            }
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该项目路径已注册");
        }
        return findById(project.id()).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在"));
    }

    @Override
    public boolean logicalDelete(Long id) {
        return mapper.deleteById(id) == 1;
    }

    private static long clampSize(long size) {
        return Math.min(Math.max(size, 1), 100);
    }

    private static long clampOffset(long offset) {
        return Math.max(offset, 0);
    }
}
