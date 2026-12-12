package com.airp.project.service;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import com.airp.common.PageQuery;
import com.airp.common.PageResult;
import com.airp.common.Sha256Hex;
import com.airp.model.domain.ResearchProject;
import com.airp.model.enums.ProjectStatus;
import com.airp.model.repo.ResearchProjectRepository;
import com.airp.project.security.ProjectPathValidator;
import com.airp.project.security.WorkspacePolicy;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.LocalDateTime;

/**
 * 项目注册只写入数据库。删除项目不会删除用户磁盘上的原始目录。
 */
@Service
public class ProjectService {

    private final ResearchProjectRepository repository;
    private final ProjectPathValidator validator;
    private final WorkspacePolicy workspacePolicy;

    public ProjectService(ResearchProjectRepository repository,
                          ProjectPathValidator validator,
                          WorkspacePolicy workspacePolicy) {
        this.repository = repository;
        this.validator = validator;
        this.workspacePolicy = workspacePolicy;
    }

    public ResearchProject create(String projectName, String projectPath, String projectDescription) {
        String name = requireName(projectName);
        String description = normalizeDescription(projectDescription);
        Path realPath = validator.validate(projectPath, workspacePolicy.allowedRoots());
        String canonical = realPath.toString();
        String hash = Sha256Hex.of(canonical);
        if (repository.findByPathHash(hash).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "该项目路径已注册");
        }
        LocalDateTime now = LocalDateTime.now();
        return repository.insert(new ResearchProject(
                null, name, canonical, hash, description, ProjectStatus.ACTIVE, now, now, 0, 0));
    }

    public ResearchProject get(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在"));
    }

    public PageResult<ResearchProject> list(long page, long size) {
        PageQuery query = new PageQuery(page, size);
        return PageResult.of(repository.count(), query.page(), query.size(), repository.page(query.offset(), query.size()));
    }

    public ResearchProject update(long id, String projectName, String projectPath, String projectDescription) {
        ResearchProject current = get(id);
        String name = requireName(projectName);
        String description = normalizeDescription(projectDescription);
        Path realPath = validator.validate(projectPath, workspacePolicy.allowedRoots());
        String canonical = realPath.toString();
        String hash = Sha256Hex.of(canonical);
        repository.findByPathHash(hash)
                .filter(existing -> !existing.id().equals(id))
                .ifPresent(existing -> {
                    throw new BusinessException(ErrorCode.CONFLICT, "该项目路径已注册");
                });
        return repository.update(new ResearchProject(
                current.id(),
                name,
                canonical,
                hash,
                description,
                current.projectStatus(),
                current.createdAt(),
                LocalDateTime.now(),
                current.deleted(),
                current.version()
        ));
    }

    public void delete(long id) {
        get(id);
        if (!repository.logicalDelete(id)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "项目不存在");
        }
    }

    private static String requireName(String projectName) {
        if (projectName == null || projectName.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目名称不能为空");
        }
        String name = projectName.trim();
        if (name.length() > 128) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目名称不能超过 128 个字符");
        }
        return name;
    }

    private static String normalizeDescription(String projectDescription) {
        if (projectDescription == null || projectDescription.isBlank()) {
            return null;
        }
        String description = projectDescription.trim();
        if (description.length() > 2000) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目描述不能超过 2000 个字符");
        }
        return description;
    }
}
