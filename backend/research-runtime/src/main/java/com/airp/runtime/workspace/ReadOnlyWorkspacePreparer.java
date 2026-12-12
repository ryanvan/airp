package com.airp.runtime.workspace;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 为每次研究复制一份临时目录，并尽量去掉写权限。
 * 这不是强安全沙箱：子进程和 Java 进程是同一个系统用户，仍然可以自行 chmod。
 * 真正挡住改写的是「不把原始目录当作工作目录」以及启动参数里的 --no-tools。
 */
public final class ReadOnlyWorkspacePreparer {

    private static final Logger log = LoggerFactory.getLogger(ReadOnlyWorkspacePreparer.class);

    public Path prepare(Path source, Path tempRoot) throws IOException {
        Path realSource = source.toRealPath();
        if (!Files.isDirectory(realSource)) {
            throw new IOException("研究项目不是目录");
        }
        Files.createDirectories(tempRoot);
        Path realTemp = tempRoot.toRealPath();
        if (realTemp.startsWith(realSource)) {
            throw new IOException("临时工作区不能放在原始项目目录里面");
        }
        Path runDir = Files.createDirectories(realTemp.resolve("run-" + UUID.randomUUID()));
        copyTree(realSource, runDir);
        makeReadOnly(runDir);
        return runDir;
    }

    public void deleteWorkspace(Path runDir, Path tempRoot) throws IOException {
        if (runDir == null) {
            return;
        }
        Path realTemp = tempRoot.toRealPath();
        Path realRun = runDir.toRealPath();
        if (realRun.equals(realTemp) || !realRun.startsWith(realTemp)) {
            throw new IOException("拒绝删除临时工作区以外的目录: " + realRun);
        }
        if (!Files.exists(realRun)) {
            return;
        }
        List<Path> paths;
        try (var walk = Files.walk(realRun)) {
            paths = walk.sorted(Comparator.reverseOrder()).toList();
        }
        // 先恢复写权限，再删除。父目录仍是只读时，删不掉里面的文件。
        for (Path path : paths) {
            makeWritable(path);
        }
        for (Path path : paths) {
            Files.deleteIfExists(path);
        }
    }

    private void copyTree(Path source, Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                if (Files.isSymbolicLink(dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (!dir.equals(source)) {
                    String name = dir.getFileName().toString();
                    if (".git".equals(name) || ".pi".equals(name)) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                }
                Files.createDirectories(target.resolve(source.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                if (Files.isSymbolicLink(file)) {
                    log.debug("跳过符号链接，避免工作区指向原始项目外部: {}", file);
                    return FileVisitResult.CONTINUE;
                }
                Path destination = target.resolve(source.relativize(file));
                Files.createDirectories(destination.getParent());
                Files.copy(file, destination);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void makeReadOnly(Path root) throws IOException {
        if (!FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            log.warn("当前文件系统没有 POSIX 权限。临时目录只是副本，不能称为强隔离沙箱。");
            return;
        }
        try (var walk = Files.walk(root)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                if (Files.isDirectory(path)) {
                    Files.setPosixFilePermissions(path, EnumSet.of(
                            PosixFilePermission.OWNER_READ,
                            PosixFilePermission.OWNER_EXECUTE,
                            PosixFilePermission.GROUP_READ,
                            PosixFilePermission.GROUP_EXECUTE,
                            PosixFilePermission.OTHERS_READ,
                            PosixFilePermission.OTHERS_EXECUTE
                    ));
                } else {
                    Files.setPosixFilePermissions(path, EnumSet.of(
                            PosixFilePermission.OWNER_READ,
                            PosixFilePermission.GROUP_READ,
                            PosixFilePermission.OTHERS_READ
                    ));
                }
            }
        }
    }

    private void makeWritable(Path path) {
        if (!FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            return;
        }
        try {
            Set<PosixFilePermission> permissions = EnumSet.copyOf(Files.getPosixFilePermissions(path));
            permissions.add(PosixFilePermission.OWNER_WRITE);
            if (Files.isDirectory(path)) {
                permissions.add(PosixFilePermission.OWNER_EXECUTE);
            }
            Files.setPosixFilePermissions(path, permissions);
        } catch (IOException ex) {
            log.debug("恢复临时文件写权限失败: {}", ex.toString());
        }
    }
}
