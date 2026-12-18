# 数据库设计

脚本：`database/init/schema.sql`。引擎 InnoDB，字符集 `utf8mb4`。

## research_project

保存规范化后的真实路径。唯一性使用路径的 SHA-256，并生成列 `active_path_hash`：只对 `deleted = 0` 的行生效。逻辑删除后可以重新注册同一路径。删除记录不会删除磁盘上的原始目录。

## research_task

状态为 `PENDING`、`QUEUED`、`RUNNING`、`CANCEL_REQUESTED`、`CANCELLED`、`SUCCEEDED`、`FAILED`、`TIMEOUT`。状态更新语句带上当前状态条件，避免并发覆盖。`version` 用于项目更新的乐观锁；任务状态以条件更新为准。

## research_agent

保存编码、提示词和模型名称。不保存 API Key。初始化时插入 `PROJECT_ANALYST`。

## agent_execution

一个任务可以有多条执行记录。`execution_id` 唯一。保存输入、最终输出、错误、进程号、会话号、开始结束时间和耗时。

应用重启时，未结束的任务和执行记录会被记为 `FAILED`。

## 架构研究工作流

`research_workflow` 记录任务使用 `ARCHITECTURE`。`research_workflow_step` 保存五个角色的并行组和状态。`research_artifact` 保存交接用的 Markdown，同一任务同一文件名只保留最新一份。已有数据库执行 `database/migrate/002_architecture_workflow.sql`。
