package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.util.UUID;

/**
 * 发给 pi 0.9.0 的一行 JSON 请求。协议要求字段 id 与 type，prompt 的正文放在 message。
 */
public final class PiRpcRequest {

    private final String id;
    private final String type;
    private final ObjectNode body;

    private PiRpcRequest(String type, ObjectNode body) {
        this.id = UUID.randomUUID().toString();
        this.type = type;
        this.body = body;
        this.body.put("id", this.id);
        this.body.put("type", type);
    }

    public static PiRpcRequest prompt(ObjectMapper mapper, String message) {
        ObjectNode body = mapper.createObjectNode();
        body.put("message", message);
        return new PiRpcRequest("prompt", body);
    }

    public static PiRpcRequest abort(ObjectMapper mapper) {
        return new PiRpcRequest("abort", mapper.createObjectNode());
    }

    public static PiRpcRequest getState(ObjectMapper mapper) {
        return new PiRpcRequest("get_state", mapper.createObjectNode());
    }

    public String id() {
        return id;
    }

    public String type() {
        return type;
    }

    public String toJsonLine(ObjectMapper mapper) throws IOException {
        return mapper.writeValueAsString(body);
    }
}
