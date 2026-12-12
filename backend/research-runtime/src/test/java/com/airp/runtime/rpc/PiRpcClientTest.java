package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiRpcClientTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void correlatesResponseByRequestId() throws Exception {
        BlockingQueue<String> stdout = new LinkedBlockingQueue<>();
        StringWriter stdin = new StringWriter();
        PiRpcClient client = new PiRpcClient(stdin, stdout, mapper);
        client.start();
        try {
            CompletableFuture<PiRpcResponse> future = client.send(PiRpcRequest.getState(mapper));
            String requestLine = stdin.toString().trim();
            String id = mapper.readTree(requestLine).get("id").asText();
            stdout.offer("{\"id\":\"" + id + "\",\"type\":\"response\",\"command\":\"get_state\",\"success\":true,\"data\":{\"sessionId\":\"s-1\"}}");
            PiRpcResponse response = future.get(2, java.util.concurrent.TimeUnit.SECONDS);
            assertTrue(response.success());
            assertEquals("s-1", response.data().get("sessionId").asText());
        } finally {
            client.close();
        }
    }

    @Test
    void illegalJsonFailsThePendingRequest() {
        BlockingQueue<String> stdout = new LinkedBlockingQueue<>();
        PiRpcClient client = new PiRpcClient(new StringWriter(), stdout, mapper);
        client.start();
        try {
            CompletableFuture<PiRpcResponse> future = client.send(PiRpcRequest.prompt(mapper, "hi"));
            stdout.offer("NOT_JSON");
            PiRpcException ex = assertThrows(PiRpcException.class,
                    () -> client.await(future, Duration.ofSeconds(2), event -> {
                    }));
            assertTrue(ex.getMessage().contains("格式错误") || ex.getMessage().contains("非法 JSON"));
        } finally {
            client.close();
        }
    }

    @Test
    void stdoutEofIsReported() {
        BlockingQueue<String> stdout = new LinkedBlockingQueue<>();
        PiRpcClient client = new PiRpcClient(new StringWriter(), stdout, mapper);
        client.start();
        try {
            CompletableFuture<PiRpcResponse> future = client.send(PiRpcRequest.getState(mapper));
            stdout.offer(PiRpcClient.EOF);
            PiRpcException ex = assertThrows(PiRpcException.class,
                    () -> client.await(future, Duration.ofSeconds(2), event -> {
                    }));
            assertTrue(ex.getMessage().contains("stdout"));
            assertTrue(client.stdoutClosed());
        } finally {
            client.close();
        }
    }
}
