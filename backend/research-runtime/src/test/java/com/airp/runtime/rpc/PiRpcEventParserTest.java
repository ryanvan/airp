package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiRpcEventParserTest {

    private final PiRpcEventParser parser = new PiRpcEventParser(new ObjectMapper());

    @Test
    void skipsBlankLineAndRejectsIllegalJson() {
        assertInstanceOf(PiRpcEventParser.ParseResult.Empty.class, parser.parseLine("  "));
        PiRpcEventParser.ParseResult.Invalid invalid =
                assertInstanceOf(PiRpcEventParser.ParseResult.Invalid.class, parser.parseLine("NOT_JSON"));
        assertEquals("非法 JSON", invalid.reason());
    }

    @Test
    void parsesLiveGetStateResponseShape() {
        String line = """
                {"command":"get_state","data":{"sessionId":"abc","isStreaming":false},"id":"state-1","success":true,"type":"response"}
                """;
        PiRpcEventParser.ParseResult.RpcResponse parsed =
                assertInstanceOf(PiRpcEventParser.ParseResult.RpcResponse.class, parser.parseLine(line));
        assertEquals("state-1", parsed.response().id());
        assertEquals("get_state", parsed.response().command());
        assertTrue(parsed.response().success());
        assertEquals("abc", parsed.response().data().get("sessionId").asText());
    }

    @Test
    void textDeltaIsNotFinalResult() {
        PiRpcEvent delta = event("{\"type\":\"text_delta\",\"delta\":\"中间\"}");
        assertTrue(delta.textDelta());
        assertNull(delta.finalText());

        PiRpcEvent nested = event("""
                {"type":"message_update","assistantMessageEvent":{"type":"text_delta","delta":"输出"}}
                """);
        assertTrue(nested.textDelta());
        assertNull(nested.finalText());
    }

    @Test
    void agentEndCarriesFinalAssistantText() {
        PiRpcEvent event = event("""
                {"type":"agent_end","messages":[{"role":"user","content":[{"type":"text","text":"问题"}]},{"role":"assistant","content":[{"type":"text","text":"最终结论"}]}]}
                """);
        assertTrue(event.agentEnd());
        assertFalse(event.fatal());
        assertEquals("最终结论", event.finalText());
    }

    @Test
    void fatalErrorEventKeepsAuthMessage() {
        PiRpcEvent event = event("""
                {"type":"error","phase":"startup","code":"auth.missing_api_key","message":"API Key 未配置","exit_code":1}
                """);
        assertTrue(event.fatal());
        assertTrue(event.failureMessage().contains("配置错误"));
        assertTrue(event.failureMessage().contains("API Key 未配置"));
    }

    private PiRpcEvent event(String json) {
        return assertInstanceOf(PiRpcEventParser.ParseResult.RpcEvent.class, parser.parseLine(json)).event();
    }
}
