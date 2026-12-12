package com.airp.project.security;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 用真实路径做白名单判断，避免字符串前缀、.. 和指向外部的符号链接绕过。
 */
@Component
public class ProjectPathValidator {

    public Path validate(String rawPath, List<String> allowedRoots) {
        if (rawPath == null || rawPath.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目路径不能为空");
        }
        if (allowedRoots == null || allowedRoots.isEmpty()) {
            throw new BusinessException(ErrorCode.PATH_FORBIDDEN, "未配置允许访问的工作区");
        }
        Path input = Path.of(rawPath.trim());
        if (!Files.exists(input)) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目路径不存在");
        }
        final Path realPath;
        try {
            realPath = input.toRealPath();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.VALIDATION, "无法解析项目真实路径");
        }
        if (!Files.isDirectory(realPath)) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目路径必须是目录");
        }
        List<Path> roots = resolveRoots(allowedRoots);
        if (roots.isEmpty()) {
            throw new BusinessException(ErrorCode.PATH_FORBIDDEN, "允许访问的工作区无法解析");
        }
        boolean allowed = roots.stream().anyMatch(realPath::startsWith);
        if (!allowed) {
            throw new BusinessException(ErrorCode.PATH_FORBIDDEN, "项目路径不在允许的工作区范围内");
        }
        return realPath;
    }

    private List<Path> resolveRoots(List<String> allowedRoots) {
        List<Path> roots = new ArrayList<>();
        for (String root : allowedRoots) {
            if (root == null || root.isBlank()) {
                continue;
            }
            try {
                Path path = Path.of(root.trim());
                if (Files.exists(path)) {
                    roots.add(path.toRealPath());
                }
            } catch (IOException ignored) {
                // 单个根目录解析失败时忽略，最后如果一个都没有再拒绝请求。
            }
        }
        return roots;
    }
}
