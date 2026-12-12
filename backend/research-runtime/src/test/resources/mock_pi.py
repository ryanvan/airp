#!/usr/bin/env python3
"""模拟 pi 0.9.0 的 JSON Lines RPC。测试用，不访问模型。"""
import json
import os
import sys
import time


def emit(payload):
    sys.stdout.write(json.dumps(payload, ensure_ascii=False) + "\n")
    sys.stdout.flush()


if "--version" in sys.argv:
    sys.stdout.write("pi 0.9.0 (mock)\n")
    sys.exit(0)

mode = os.environ.get("MOCK_PI_MODE", "ok")

if mode == "close-stdout":
    sys.exit(0)

if mode == "bad-json":
    sys.stdout.write("NOT_JSON\n")
    sys.stdout.flush()
    sys.exit(1)

if mode == "error":
    emit({
        "type": "error",
        "phase": "startup",
        "code": "auth.missing_api_key",
        "message": "API Key 未配置",
        "exit_code": 1,
    })
    sys.exit(1)

if mode == "nonzero":
    emit({"type": "agent_start"})
    sys.exit(2)

if mode == "stderr-exit":
    chunk = "e" * 1024
    for _ in range(2048):
        sys.stderr.write(chunk)
    sys.stderr.flush()
    emit({"type": "agent_start"})
    sys.exit(0)

if mode == "stderr-flood":
    chunk = "e" * 1024
    for _ in range(2048):
        sys.stderr.write(chunk)
    sys.stderr.flush()

if mode == "hang":
    emit({"type": "agent_start"})
    time.sleep(3600)
    sys.exit(0)

while True:
    line = sys.stdin.readline()
    if line == "":
        break
    line = line.strip()
    if not line:
        continue
    try:
        message = json.loads(line)
    except json.JSONDecodeError:
        continue
    kind = message.get("type")
    request_id = message.get("id")
    if kind == "get_state":
        emit({
            "id": request_id,
            "type": "response",
            "command": "get_state",
            "success": True,
            "data": {"sessionId": "mock-session"},
        })
    elif kind == "prompt":
        if mode == "cancel":
            emit({"type": "agent_start"})
            continue
        emit({"type": "agent_start"})
        emit({"type": "text_delta", "delta": "中间"})
        emit({
            "type": "message_update",
            "assistantMessageEvent": {"type": "text_delta", "delta": "输出"},
        })
        emit({"type": "tool_execution_start", "toolName": "read"})
        emit({
            "type": "agent_end",
            "messages": [{
                "role": "assistant",
                "content": [{"type": "text", "text": "最终结论"}],
            }],
        })
        emit({
            "id": request_id,
            "type": "response",
            "command": "prompt",
            "success": True,
            "data": {"done": True},
        })
        sys.exit(0)
    elif kind == "abort":
        emit({
            "id": request_id,
            "type": "response",
            "command": "abort",
            "success": True,
            "data": {},
        })
        sys.exit(0)

sys.exit(0)
