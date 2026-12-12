package com.airp.project.service;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import com.airp.model.domain.ResearchProject;
import com.airp.model.repo.ResearchProjectRepository;
import com.airp.project.security.ProjectPathValidator;
import com.airp.project.security.WorkspacePolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectServiceTest {

    @Test
    void createsRejectsDuplicateAndDeletesWithoutTouchingFiles(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("allowed"));
        Path projectDir = Files.createDirectories(root.resolve("demo"));
        Path marker = Files.writeString(projectDir.resolve("keep.txt"), "stay");
        MemoryProjects repository = new MemoryProjects();
        ProjectService service = new ProjectService(repository, new ProjectPathValidator(), () -> List.of(root.toString()));

        ResearchProject created = service.create("演示", projectDir.toString(), "描述");
        assertEquals(projectDir.toRealPath().toString(), created.projectPath());
        BusinessException duplicate = assertThrows(BusinessException.class,
                () -> service.create("另一个", projectDir.toString(), null));
        assertEquals(ErrorCode.CONFLICT, duplicate.errorCode());

        ResearchProject updated = service.update(created.id(), "新名称", projectDir.toString(), "新描述");
        assertEquals("新名称", updated.projectName());
        service.delete(created.id());
        assertEquals("stay", Files.readString(marker));
        assertEquals(ErrorCode.NOT_FOUND, assertThrows(BusinessException.class, () -> service.get(created.id())).errorCode());
        assertTrue(Files.exists(marker));
    }

    private static final class MemoryProjects implements ResearchProjectRepository {
        private final ConcurrentHashMap<Long, ResearchProject> rows = new ConcurrentHashMap<>();
        private final AtomicLong ids = new AtomicLong();

        @Override
        public ResearchProject insert(ResearchProject project) {
            long id = ids.incrementAndGet();
            ResearchProject saved = copy(id, project, project.version());
            rows.put(id, saved);
            return saved;
        }

        @Override
        public Optional<ResearchProject> findById(Long id) {
            ResearchProject project = rows.get(id);
            return project == null || project.deleted() == 1 ? Optional.empty() : Optional.of(project);
        }

        @Override
        public Optional<ResearchProject> findByPathHash(String pathHash) {
            return rows.values().stream()
                    .filter(project -> project.deleted() == 0 && pathHash.equals(project.pathHash()))
                    .findFirst();
        }

        @Override
        public List<ResearchProject> page(long offset, long size) {
            return rows.values().stream().filter(project -> project.deleted() == 0).toList();
        }

        @Override
        public long count() {
            return rows.values().stream().filter(project -> project.deleted() == 0).count();
        }

        @Override
        public ResearchProject update(ResearchProject project) {
            ResearchProject saved = copy(project.id(), project, project.version() + 1);
            rows.put(project.id(), saved);
            return saved;
        }

        @Override
        public boolean logicalDelete(Long id) {
            ResearchProject current = rows.get(id);
            if (current == null || current.deleted() == 1) {
                return false;
            }
            rows.put(id, new ResearchProject(
                    current.id(), current.projectName(), current.projectPath(), current.pathHash(),
                    current.projectDescription(), current.projectStatus(), current.createdAt(),
                    current.updatedAt(), 1, current.version()));
            return true;
        }

        private static ResearchProject copy(Long id, ResearchProject project, int version) {
            return new ResearchProject(
                    id, project.projectName(), project.projectPath(), project.pathHash(),
                    project.projectDescription(), project.projectStatus(), project.createdAt(),
                    project.updatedAt(), project.deleted(), version);
        }
    }
}
