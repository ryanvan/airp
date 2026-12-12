package com.airp.project.security;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProjectPathValidatorTest {

    private final ProjectPathValidator validator = new ProjectPathValidator();

    @Test
    void acceptsRealDirectoryInsideAllowedRoot(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("allowed"));
        Path project = Files.createDirectories(root.resolve("project"));
        assertEquals(project.toRealPath(), validator.validate(project.toString(), List.of(root.toString())));
    }

    @Test
    void rejectsMissingPathParentTraversalAndExternalSymlink(@TempDir Path temp) throws Exception {
        Path root = Files.createDirectories(temp.resolve("allowed"));
        Path outside = Files.createDirectories(temp.resolve("outside"));
        BusinessException missing = assertThrows(BusinessException.class,
                () -> validator.validate(root.resolve("missing").toString(), List.of(root.toString())));
        assertEquals(ErrorCode.VALIDATION, missing.errorCode());

        Files.createDirectories(root.resolve("nested"));
        BusinessException traversal = assertThrows(BusinessException.class,
                () -> validator.validate(root.resolve("nested/../../outside").toString(), List.of(root.toString())));
        assertEquals(ErrorCode.PATH_FORBIDDEN, traversal.errorCode());

        Path link = Files.createSymbolicLink(root.resolve("link"), outside);
        BusinessException symlink = assertThrows(BusinessException.class,
                () -> validator.validate(link.toString(), List.of(root.toString())));
        assertEquals(ErrorCode.PATH_FORBIDDEN, symlink.errorCode());

        Path file = Files.writeString(root.resolve("file.txt"), "x");
        BusinessException notDirectory = assertThrows(BusinessException.class,
                () -> validator.validate(file.toString(), List.of(root.toString())));
        assertEquals(ErrorCode.VALIDATION, notDirectory.errorCode());
    }

    @Test
    void rejectsBlankPathAndEmptyAllowList(@TempDir Path temp) throws Exception {
        Path project = Files.createDirectories(temp.resolve("project"));
        assertEquals(ErrorCode.VALIDATION, assertThrows(BusinessException.class,
                () -> validator.validate("  ", List.of(temp.toString()))).errorCode());
        assertEquals(ErrorCode.PATH_FORBIDDEN, assertThrows(BusinessException.class,
                () -> validator.validate(project.toString(), List.of())).errorCode());
    }
}
