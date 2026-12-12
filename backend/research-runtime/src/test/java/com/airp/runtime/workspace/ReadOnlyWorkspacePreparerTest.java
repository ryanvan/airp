package com.airp.runtime.workspace;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReadOnlyWorkspacePreparerTest {

    private final ReadOnlyWorkspacePreparer preparer = new ReadOnlyWorkspacePreparer();

    @Test
    void copiesProjectWithoutChangingSourceOrFollowingExternalLinks(@TempDir Path temp) throws Exception {
        Path source = Files.createDirectories(temp.resolve("source"));
        Path outside = Files.createDirectories(temp.resolve("outside"));
        Files.writeString(source.resolve("keep.txt"), "original");
        Files.writeString(outside.resolve("secret.txt"), "secret");
        Files.createSymbolicLink(source.resolve("escape"), outside);
        Path snapshot = preparer.prepare(source, temp.resolve("snapshots"));
        assertEquals("original", Files.readString(source.resolve("keep.txt")));
        assertEquals("original", Files.readString(snapshot.resolve("keep.txt")));
        assertFalse(Files.isWritable(snapshot.resolve("keep.txt")));
        assertTrue(Files.notExists(snapshot.resolve("escape")));
        assertTrue(Files.notExists(snapshot.resolve("secret.txt")));
        preparer.deleteWorkspace(snapshot, temp.resolve("snapshots"));
        assertEquals("original", Files.readString(source.resolve("keep.txt")));
        assertTrue(Files.notExists(snapshot));
    }
}
