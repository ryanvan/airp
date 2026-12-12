package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 服务端推送的事件。text_delta 只是中间片段，不能当成最终结果。
 */
public final class PiRpcEvent {

    private final String type;
    private final JsonNode raw;
    private final String parseError;

    private PiRpcEvent(String type, JsonNode raw, String parseError) {
        this.type = type;
        this.raw = raw;
        this.parseError = parseError;
    }

    public static PiRpcEvent of(String type, JsonNode raw) {
        return new PiRpcEvent(type, raw, null);
    }

    public static PiRpcEvent invalid(String reason) {
        return new PiRpcEvent("invalid_json", null, reason);
    }

    public String type() {
        return type;
    }

    public JsonNode raw() {
        return raw;
    }

    public boolean textDelta() {
        if ("text_delta".equals(type) || "thinking_delta".equals(type)) {
            return true;
        }
        if (raw == null) {
            return false;
        }
        JsonNode nested = raw.get("assistantMessageEvent");
        if (nested == null || !nested.isObject()) {
            return false;
        }
        String nestedType = nested.path("type").asText("");
        return "text_delta".equals(nestedType) || "thinking_delta".equals(nestedType);
    }

    public boolean agentEnd() {
        return "agent_end".equals(type);
    }

    public boolean fatal() {
        return "error".equals(type) || "invalid_json".equals(type) || agentEndError() != null;
    }

    public String failureMessage() {
        if (parseError != null) {
            return parseError;
        }
        if ("error".equals(type) && raw != null) {
            String code = raw.path("code").asText("");
            String message = raw.path("message").asText("pi 返回错误事件");
            if (code.startsWith("auth.")) {
                return "配置错误: " + message;
            }
            return code.isBlank() ? message : code + ": " + message;
        }
        String agentError = agentEndError();
        if (agentError != null) {
            return agentError;
        }
        return "pi RPC 失败";
    }

    /**
     * 只从 agent_end 提取助手最终文本。没有结束事件时返回 null。
     */
    public String finalText() {
        if (!agentEnd() || raw == null || agentEndError() != null) {
            return null;
        }
        JsonNode messages = raw.get("messages");
        if (messages != null && messages.isArray()) {
            String last = null;
            for (JsonNode message : messages) {
                if (isUser(message)) {
                    continue;
                }
                String text = textOf(message);
                if (text != null && !text.isBlank()) {
                    last = text;
                }
            }
            if (last != null) {
                return last;
            }
        }
        String direct = textOf(raw);
        if (direct != null && !direct.isBlank()) {
            return direct;
        }
        return raw.toString();
    }

    private String agentEndError() {
        if (!agentEnd() || raw == null) {
            return null;
        }
        JsonNode error = raw.get("error");
        if (error == null || error.isNull()) {
            return null;
        }
        if (error.isTextual()) {
            return error.asText().isBlank() ? null : error.asText();
        }
        return error.toString();
    }

    private static boolean isUser(JsonNode message) {
        String role = message.path("role").asText("");
        String type = message.path("type").asText("");
        return "user".equals(role) || "user".equals(type);
    }

    private static String textOf(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        JsonNode text = node.get("text");
        if (text != null && text.isTextual() && !text.asText().isBlank()) {
            return text.asText();
        }
        JsonNode content = node.get("content");
        if (content == null || content.isNull()) {
            return null;
        }
        if (content.isTextual()) {
            return content.asText();
        }
        if (!content.isArray()) {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (JsonNode block : content) {
            String blockType = block.path("type").asText("");
            if (!blockType.isEmpty() && !"text".equals(blockType)) {
                continue;
            }
            JsonNode blockText = block.get("text");
            if (blockText != null && blockText.isTextual()) {
                builder.append(blockText.asText());
            }
        }
        return builder.isEmpty() ? null : builder.toString();
    }
}
