package com.airp.runtime.process;

import com.airp.runtime.executor.AgentExecutionContext;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 只使用本机 `pi --help` 里确认过的参数。用户问题不进入参数数组，而是走 RPC stdin。
 * @author ryan
 */
public final class PiCommandLine {

    private PiCommandLine() {
    }

    public static List<String> build(Path executable, PiRuntimeSettings settings, AgentExecutionContext context) {
        List<String> command = new ArrayList<>();
        command.add(executable.toString());
        command.add("--mode");
        command.add("rpc");
        command.add("--no-session");
        command.add("--no-skills");
        command.add("--no-context-files");
        command.add("--no-prompt-templates");
        if (settings.noTools()) {
            command.add("--no-tools");
            command.add("--hide-cwd-in-prompt");
        } else {
            String tools = context.tools().isEmpty() ? "read,grep,find,ls" : String.join(",", context.tools());
            command.add("--tools");
            command.add(tools);
            command.add("--no-implicit-tools");
            command.add("--approval-mode");
            command.add("yolo");
        }
        String provider = firstNonBlank(context.provider(), settings.provider());
        if (provider != null) {
            command.add("--provider");
            command.add(provider);
        }
        String model = firstNonBlank(context.model(), settings.model());
        if (model != null) {
            command.add("--model");
            command.add(model);
        }
        if (context.systemPrompt() != null && !context.systemPrompt().isBlank()) {
            command.add("--system-prompt");
            command.add(context.systemPrompt());
        }
        return List.copyOf(command);
    }

    private static String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) {
            return preferred;
        }
        if (fallback != null && !fallback.isBlank()) {
            return fallback;
        }
        return null;
    }
}
