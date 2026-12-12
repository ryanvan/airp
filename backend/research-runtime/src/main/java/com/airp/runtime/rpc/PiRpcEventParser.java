package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 按行解析 pi 0.9.0 的 JSON Lines。空行跳过，非法 JSON 不中断解析器本身，由调用方决定失败。
 */
public final class PiRpcEventParser {

    private final ObjectMapper mapper;

    public PiRpcEventParser(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public ParseResult parseLine(String line) {
        if (line == null) {
            return new ParseResult.Empty();
        }
        String trimmed = line.trim();
        if (trimmed.isEmpty()) {
            return new ParseResult.Empty();
        }
        final JsonNode node;
        try {
            node = mapper.readTree(trimmed);
        } catch (Exception ex) {
            return new ParseResult.Invalid(trimmed, "非法 JSON");
        }
        if (node == null || !node.isObject()) {
            return new ParseResult.Invalid(trimmed, "RPC 帧必须是 JSON 对象");
        }
        if (!node.hasNonNull("type") || node.get("type").asText().isBlank()) {
            return new ParseResult.Invalid(trimmed, "缺少 type");
        }
        String type = node.get("type").asText();
        if ("response".equals(type)) {
            String error = node.hasNonNull("error") ? node.get("error").asText() : null;
            return new ParseResult.RpcResponse(new PiRpcResponse(
                    node.hasNonNull("id") ? node.get("id").asText() : null,
                    node.path("command").asText(null),
                    node.path("success").asBoolean(false),
                    node.get("data"),
                    error
            ));
        }
        return new ParseResult.RpcEvent(PiRpcEvent.of(type, node));
    }

    public sealed interface ParseResult {
        record Empty() implements ParseResult {
        }

        record Invalid(String raw, String reason) implements ParseResult {
        }

        record RpcResponse(PiRpcResponse response) implements ParseResult {
        }

        record RpcEvent(PiRpcEvent event) implements ParseResult {
        }
    }
}
