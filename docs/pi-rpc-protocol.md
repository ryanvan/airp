# pi 0.9.0 RPC 协议

锁定版本：本机二进制 `pi 0.9.0 (1a7d2d2bd 2026-11-21T16:20:23Z)`。

官方标签：`v0.9.0`，提交 `1a7d2d2bdbb0e080e9bee0dd89e4f3a5c535b0b5`。

仓库：<https://github.com/Dicklesworthstone/pi_agent_rust>

协议文档：<https://github.com/Dicklesworthstone/pi_agent_rust/blob/v0.9.0/docs/rpc.md>

短哈希和发布标签一致。实现只按这个标签，不按 `main` 分支的后续变更。

## 已核对的启动方式

`pi --help` 确认这些参数存在：

```text
pi --mode rpc
--no-session
--no-tools
--tools
--approval-mode
--no-skills
--no-context-files
--no-prompt-templates
--hide-cwd-in-prompt
--system-prompt
--provider
--model
```

`--rpc` 是 `--mode rpc` 的别名。本机 0.9.0 在 `pi --mode rpc --no-implicit-tools` 下可以完成 `get_state`。通信是 stdin/stdout 上的 JSON Lines，一行一个 JSON 对象。stderr 单独输出，不能和 stdout 合并。

## 已核对的消息

请求：

```json
{"id":"req-1","type":"command_name"}
```

`prompt` 的正文字段是 `message`。`abort` 只表示收到取消请求，原来的 prompt 仍要等到自己的结束。`get_state` 不调用模型。

本机实际返回过：

```json
{"command":"get_state","data":{"sessionId":"...","isStreaming":false},"id":"state-1","success":true,"type":"response"}
```

因此响应信封使用 `id`、`type=response`、`command`、`success`、`data`、`error`。

官方事件名包括 `agent_start`、`text_delta`、`thinking_delta`、`tool_execution_start`、`tool_execution_update`、`tool_execution_end`、`agent_end`，以及致命的 `error`。`error` 文档给出的形状是：

```json
{"type":"error","phase":"startup","code":"auth.missing_api_key","message":"…","exit_code":1}
```

`code` 以 `auth.` 开头时，任务失败原因写成配置错误。

## 最终结果

`text_delta` 和 `message_update.assistantMessageEvent` 里的 `text_delta` 都只是中间片段。

最终文本只从 `agent_end` 提取：优先取 `messages` 里最后一条非 user 消息的 `content` 文本。没有 `agent_end` 时，即使进程退出码是 0，也记为失败。退出码非零并且没有成功的 `agent_end` 时，记为失败。

`agent_end.messages` 在官方 JSON 测试里出现过，但本文件没有把助手消息的全部字段都当成已经在本机 RPC 输出里逐项核对。提取逻辑因此同时接受字符串 `content`、`text` 字段和 `{type:text,text}` 内容块。真实模型冒烟还没有在这次构建里跑过。
