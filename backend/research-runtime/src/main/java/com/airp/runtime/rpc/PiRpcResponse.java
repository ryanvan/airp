package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * pi 对某条请求的响应信封。本机 0.9.0 的 get_state 已核对过这组字段。
 */
public record PiRpcResponse(
        String id,
        String command,
        boolean success,
        JsonNode data,
        String error
) {
}
