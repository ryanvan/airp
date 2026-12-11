# AIRP 第一阶段开发总任务书
## 基础工程、数据持久化与 Agent Runtime

你现在是 AIRP（AI Research Platform）项目的高级 Java 架构师和核心开发工程师。

你的任务不是一次性生成大量代码，而是基于当前工程目录，逐步构建一个可以实际运行、可以通过 Maven 编译和测试、可以通过 REST API 调用 pi_agent_rust 并将结果持久化到 MySQL 的系统。

**第一阶段只开发后端基础工程和 Agent Runtime。在第一阶段验收通过之前，禁止开始 Vue 页面开发。**

---

# 一、项目目标

AIRP 是一个个人 AI 技术研究助手。

第一阶段需要完成以下完整链路：

```text
用户提交研究问题
       |
       v
Spring Boot REST API
       |
       v
创建 research_task
       |
       v
任务进入线程池
       |
       v
Agent Executor
       |
       v
PiProcessManager
       |
       v
启动 pi_agent_rust
       |
       v
PiRpcClient
       |
       v
调用大模型
       |
       v
接收 Agent 最终结果
       |
       v
保存 agent_execution
       |
       v
更新 research_task 状态
       |
       v
用户通过 REST API 查询执行结果
```

第一阶段暂时不实现完整的多 Agent 协作工作流。

先实现一个可运行的单 Agent 执行链路，为后续多 Agent 编排打基础。

# 二、技术栈

| 组件 | 技术 |
|---|---|
| JDK | Java 17 |
| 后端框架 | Spring Boot 3 |
| 构建工具 | Maven |
| ORM | MyBatis-Plus |
| 数据库 | MySQL 8 |
| 缓存 | Redis 7 |
| Agent Runtime | pi_agent_rust |
| JSON | Jackson |
| 参数校验 | Jakarta Validation |
| 日志 | SLF4J + Logback |
| 测试 | JUnit 5 + Mockito |
| 集成测试 | Testcontainers（环境支持时） |
| 部署 | Docker Compose |

开发环境为 macOS Apple Silicon。

后续需要支持 Linux x86_64 和 ARM64 环境，但不能假定不同平台的 pi_agent_rust 安装包和二进制文件完全相同。

# 三、第一步：检查现有工程

开始任何代码修改之前，必须先检查当前工程目录。

检查内容：

1. 当前目录结构。
2. 是否已经存在 Maven 工程。
3. 是否已经存在 pom.xml。
4. 当前 JDK 和 Maven 版本。
5. 是否已经存在 Spring Boot 启动类。
6. 是否已经存在 MySQL、Redis 配置。
7. 是否已经安装 pi_agent_rust。
8. 当前 Git 分支及工作区修改情况。
9. 是否存在已有代码、配置或文件需要保留。

禁止直接覆盖已有文件。

如果目录已经存在工程，必须在现有工程基础上调整，不得无理由重建。

首先输出：

- 当前工程目录结构。
- 当前环境信息。
- 已存在的文件和模块。
- 发现的问题。
- 建议采用的工程结构。
- 第一阶段实施计划。

**在完成工程检查和实施计划输出之前，不允许开始修改文件。**

# 四、Maven 多模块设计

采用 Maven 多模块工程。

建议根目录：

```text
airp/
├── pom.xml
├── backend/
│   ├── research-common/
│   ├── research-model/
│   ├── research-infrastructure/
│   ├── research-runtime/
│   ├── research-agent/
│   ├── research-project/
│   ├── research-task/
│   ├── research-report/
│   ├── research-web/
│   └── research-bootstrap/
├── database/
│   └── init/
│       └── schema.sql
├── deploy/
│   └── docker/
├── docs/
│   ├── architecture.md
│   ├── module-dependencies.md
│   ├── database-design.md
│   └── pi-rpc-protocol.md
└── README.md
```

如果当前工程已有合理结构，可以保留并说明调整原因。

## 4.1 模块职责

### research-common

公共基础模块：

- 统一异常。
- 统一响应对象。
- 常量。
- 通用工具类。
- 通用分页对象。
- 基础枚举。

不得依赖其他业务模块。

### research-model

领域模型模块：

- Project、Task、Agent、Execution 领域模型。
- 任务状态枚举。
- Agent 类型枚举。
- Repository 接口。
- 领域层使用的基础 DTO。

不得依赖 Spring Web、MyBatis-Plus 或具体数据库实现。

### research-infrastructure

基础设施模块：

- MyBatis-Plus 配置。
- MySQL 数据访问实现。
- Entity。
- Mapper。
- Repository 实现。
- Redis 配置。
- 数据库相关配置。

依赖 research-common、research-model。

### research-runtime

Agent Runtime 模块：

- PiRpcClient。
- PiProcessManager。
- PiAgentExecutor。
- Pi RPC 请求和事件模型。
- 进程生命周期管理。
- RPC 协议解析。
- Runtime 异常处理。

依赖 research-common、research-model。

不得依赖 Controller 和业务 Web 模块。

### research-agent

Agent 业务模块：

- Agent 执行服务。
- Agent 配置读取。
- Agent 执行上下文。
- Agent 结果处理。
- Agent 执行记录管理。

负责调用 research-runtime。

### research-project

研究项目管理模块：

- 创建项目。
- 修改项目。
- 删除项目。
- 查询项目。
- 项目路径管理。
- 项目目录白名单校验。

### research-task

研究任务管理模块：

- 创建任务。
- 查询任务。
- 任务状态管理。
- 任务异步调度。
- 任务取消。
- 超时管理。
- 任务结果持久化。
- 任务执行失败处理。

### research-report

研究结果和报告模块。

第一阶段只需要预留基本的数据访问能力，不实现完整报告生成。

### research-web

REST API 模块：

- ProjectController。
- ResearchTaskController。
- DTO。
- 参数校验。
- 全局异常处理。
- API 响应封装。

Controller 不得直接执行 Agent 耗时任务。

### research-bootstrap

Spring Boot 启动模块：

- Spring Boot 启动类。
- application.yml。
- Bean 装配。
- 线程池配置。
- 各模块配置整合。

## 4.2 模块依赖关系

必须遵循以下依赖方向：

```text
research-common
       |
       v
research-model
       |
       +-------------------+
       |                   |
       v                   v
research-infrastructure  research-runtime
       |                   |
       |                   v
       |              research-agent
       |                   |
       v                   v
research-project       research-task
       |                   |
       +---------+---------+
                 |
                 v
            research-web
                 |
                 v
          research-bootstrap
```

注意：上图表达主要依赖方向，不代表所有模块必须直接依赖相邻模块。

具体要求：

1. 禁止循环依赖。
2. research-model 不得依赖 infrastructure。
3. research-runtime 不得依赖 web。
4. Controller 不得直接调用 PiRpcClient。
5. research-bootstrap 负责最终装配。
6. 数据库实现不得反向依赖业务 Service。
7. 需要通过 Maven dependency tree 检查依赖关系。

请为所有模块创建完整 pom.xml。

不能只创建目录或空模块。

# 五、Spring Boot 配置

创建可运行的 Spring Boot 启动模块。

要求：

1. JDK 17。
2. Spring Boot 3。
3. MyBatis-Plus。
4. MySQL 8。
5. Redis 7。
6. Jackson。
7. Jakarta Validation。
8. Actuator。
9. 合理的日志配置。

配置必须支持：

```text
application.yml
application-local.yml
application-prod.yml
```

数据库地址、账号、密码、Redis 密码、模型 API Key、pi_agent_rust 路径等全部通过环境变量或外部配置注入。

禁止将真实 API Key 写入：

- Java 源码。
- application.yml。
- Git 仓库。
- Dockerfile。
- Docker Compose 默认配置。

提供 `.env.example`，只能放占位符。

# 六、MySQL 数据库设计

创建初始化 SQL：

```text
database/init/schema.sql
```

第一阶段至少创建以下四张核心表：

## 6.1 research_project

字段：

- id
- project_name
- project_path
- project_description
- project_status
- created_at
- updated_at
- deleted

要求：

- project_path 保存规范化后的项目路径。
- 项目路径必须经过白名单验证。
- 项目删除不能直接影响原始项目文件。

## 6.2 research_task

字段：

- id
- project_id
- task_name
- task_question
- task_status
- priority
- agent_type
- timeout_seconds
- error_message
- started_at
- completed_at
- created_at
- updated_at

任务状态至少支持：

```text
PENDING
QUEUED
RUNNING
CANCEL_REQUESTED
CANCELLED
SUCCEEDED
FAILED
TIMEOUT
```

状态变更必须经过统一的 TaskService 管理。

禁止在 Controller、Mapper 或多个 Service 中随意修改任务状态。

## 6.3 research_agent

字段：

- id
- agent_code
- agent_name
- agent_type
- system_prompt
- model_provider
- model_name
- enabled
- created_at
- updated_at

API Key 不得存入该表的明文配置字段。

## 6.4 agent_execution

字段：

- id
- task_id
- agent_id
- execution_id
- process_id
- session_id
- execution_status
- input_content
- output_content
- error_message
- started_at
- completed_at
- duration_ms
- created_at
- updated_at

要求：

- 一个任务允许存在多条执行记录。
- execution_id 必须具有唯一性。
- 记录最终 Agent 输出。
- 记录异常信息。
- 记录进程退出信息。
- 不能只将结果保存在 Java 内存中。

所有表必须包含合理的：

- 主键。
- 索引。
- 唯一约束。
- 字段类型。
- 时间字段。
- 注释。

使用 InnoDB 和 utf8mb4。

SQL 必须能够在 MySQL 8 环境直接执行。

同时创建必要的初始 Agent 数据。

# 七、实体和 Mapper

完成以下实体：

- ResearchProjectEntity
- ResearchTaskEntity
- ResearchAgentEntity
- AgentExecutionEntity

完成对应 Mapper：

- ResearchProjectMapper
- ResearchTaskMapper
- ResearchAgentMapper
- AgentExecutionMapper

要求：

1. 使用 MyBatis-Plus。
2. 统一主键策略。
3. 统一时间字段处理。
4. 合理使用逻辑删除。
5. 合理使用乐观锁或条件更新，防止并发状态覆盖。
6. 查询条件必须考虑逻辑删除。
7. Mapper 不得承担业务逻辑。
8. Entity 不直接暴露为 REST API 响应对象。

完成必要的单元测试和数据库集成测试。

# 八、研究项目 CRUD

实现 ProjectService 和 ProjectController。

REST API：

```http
POST   /api/projects
GET    /api/projects
GET    /api/projects/{id}
PUT    /api/projects/{id}
DELETE /api/projects/{id}
```

创建项目时必须校验：

1. 项目路径不能为空。
2. 路径必须存在。
3. 路径必须是目录。
4. 路径必须属于配置的允许目录。
5. 必须解析真实路径，不能只做字符串前缀判断。
6. 必须处理 `../` 路径穿越。
7. 必须处理符号链接指向白名单外目录的情况。
8. 不允许重复注册同一个规范化路径。

白名单通过配置管理，例如：

```yaml
airp:
  workspace:
    allowed-roots:
      - ${AIRP_WORKSPACE_ROOT:/Users/Shared/airp-workspaces}
```

不能允许用户通过 API 任意指定系统目录。

删除项目只删除 AIRP 数据库记录，不删除用户原始项目目录。

# 九、研究任务管理

实现：

- ResearchTaskService。
- ResearchTaskController。
- ResearchTaskScheduler。
- TaskExecutor。
- TaskStateManager。

REST API：

```http
POST /api/research/tasks
GET  /api/research/tasks/{id}
GET  /api/research/tasks
POST /api/research/tasks/{id}/cancel
```

提交任务请求示例：

```json
{
  "projectId": 1,
  "taskName": "Spring Boot 架构分析",
  "question": "分析当前项目的模块结构、技术栈和潜在架构问题",
  "agentType": "PROJECT_ANALYST",
  "timeoutSeconds": 300
}
```

提交任务的响应：

```json
{
  "code": 0,
  "message": "任务已提交",
  "data": {
    "taskId": 10001,
    "status": "QUEUED"
  }
}
```

要求：

1. Controller 只负责参数校验和提交任务。
2. 创建任务后立即持久化。
3. 任务通过有界线程池异步执行。
4. 线程池必须设置核心线程数、最大线程数和队列容量。
5. 禁止使用无界队列。
6. 禁止在 HTTP 请求线程中执行 pi_agent_rust。
7. 必须防止重复执行同一个任务。
8. 必须处理任务提交时线程池拒绝的情况。
9. 任务取消必须能够传递到正在运行的 Agent。
10. 所有任务状态变化必须持久化。
11. 应用重启后，不允许把遗留 RUNNING 任务当成仍在执行的任务。
12. 启动恢复时应将无法恢复的遗留任务标记为 FAILED，并记录服务中断原因。

取消操作需要明确区分：

- 任务还在队列中：从可执行队列中取消，更新为 CANCELLED。
- 任务正在运行：更新为 CANCEL_REQUESTED，向 Runtime 发送 abort 或终止信号。
- Agent 已结束：根据实际执行结果完成状态收敛。
- 任务已经结束：取消接口应返回明确结果，不得重复修改终态。

# 十、pi_agent_rust 版本和 RPC 协议

这是整个项目最重要的技术约束之一。

**禁止凭经验猜测 pi_agent_rust 的 RPC 协议。**

开始编写 PiRpcClient 之前，必须先完成以下工作：

1. 检查本机安装的 pi_agent_rust 版本。
2. 确认官方 GitHub 仓库地址。
3. 检查对应版本的官方 RPC 文档。
4. 检查该版本源码或协议定义。
5. 确认启动参数。
6. 确认 stdin/stdout 的通信格式。
7. 确认请求消息格式。
8. 确认事件消息格式。
9. 确认最终结果事件及其字段。
10. 确认 abort、超时和进程退出的行为。

将确认的版本固定下来，写入：

```text
docs/pi-rpc-protocol.md
```

同时在配置中固定版本：

```yaml
airp:
  pi:
    version: ${PI_AGENT_VERSION}
    executable: ${PI_AGENT_EXECUTABLE:pi}
    rpc-mode: true
```

版本升级时必须重新核对协议，不能默认兼容。

如果本机版本与官方文档不一致，必须明确指出。

如果无法确认某个字段或事件的含义，停止该部分实现并报告，不允许编造。

## 10.1 RPC 协议适配

实现：

```text
PiRpcClient
PiRpcRequest
PiRpcEvent
PiRpcEventParser
PiRpcException
```

要求：

1. 按固定版本的官方协议发送请求。
2. 使用 JSON Lines 通信时，必须按行解析。
3. 正确处理请求 ID 和响应关联。
4. 正确处理异步事件。
5. 识别 Agent 开始、文本输出、工具执行、最终结束等事件。
6. 区分中间输出和最终结果。
7. 不能将中间 text_delta 直接当成最终结果。
8. 不能依赖某个事件一定先于另一个事件到达。
9. 处理空行、非法 JSON、未知事件。
10. 处理 stdout 意外关闭。
11. 处理 stderr 输出。
12. 处理 RPC 错误响应。
13. 处理进程退出但未收到正常结束事件的情况。

stdout 和 stderr 必须使用独立读取线程或等价的非阻塞机制。

严禁将 stderr 和 stdout 合并。

不能因为 stderr 输出较多导致子进程阻塞。

不能因为只读取 stdout 而导致 stderr 缓冲区填满。

# 十一、PiProcessManager

实现：

```text
PiProcessManager
PiProcessHandle
PiProcessConfig
```

职责：

1. 创建 pi_agent_rust 子进程。
2. 管理 Process 生命周期。
3. 管理进程 ID。
4. 管理 stdin。
5. 管理 stdout。
6. 管理 stderr。
7. 管理进程退出。
8. 管理超时。
9. 管理取消。
10. 释放资源。

要求：

- 使用 ProcessBuilder。
- 不使用 shell 拼接用户输入执行命令。
- 使用参数数组传递启动参数。
- 工作目录必须是受控工作区。
- 每个任务具有独立执行上下文。
- 子进程退出后必须释放线程、流和其他资源。
- 取消时必须先尝试协议支持的正常 abort。
- 超过宽限时间仍未退出时，执行强制终止。
- 必须处理子进程已经退出的情况。
- 必须处理 Java 进程关闭时的子进程清理。
- 必须限制同时运行的 pi 子进程数量。

不要仅依靠 Future.cancel(true) 终止外部进程。

# 十二、PiAgentExecutor

实现：

```text
PiAgentExecutor
AgentExecutionContext
AgentExecutionResult
AgentExecutionException
```

职责：

1. 接收研究任务。
2. 构建 Agent 执行上下文。
3. 创建独立执行进程。
4. 发送研究问题。
5. 接收 RPC 事件。
6. 提取最终结果。
7. 处理超时。
8. 处理取消。
9. 处理异常。
10. 返回统一执行结果。

最终结果至少包括：

```text
executionId
taskId
status
outputContent
errorMessage
startedAt
completedAt
durationMs
processExitCode
```

不能把整个 RPC 事件流直接当成 Agent 最终结果。

如果 Agent 没有正常结束事件，必须结合进程退出状态判断是否成功。

如果进程退出码非零，且没有有效的最终成功结果，应视为执行失败。

# 十三、原始项目文件保护

这是硬性安全要求。

**Agent 只允许研究项目，不允许修改用户原始项目。**

不能只在 System Prompt 中告诉 Agent 不要修改文件。

必须提供实际的文件系统保护措施。

建议第一阶段采用：

1. 只允许注册白名单目录。
2. 为每个研究任务创建独立临时工作区。
3. 将原项目内容复制或快照到独立工作区。
4. Agent 只能访问该工作区。
5. 工作区必须设置只读权限或只读挂载。
6. 不允许将原项目目录直接作为 Agent 的可写工作目录。
7. 不允许 Agent 使用任意系统命令修改原项目。
8. 不允许将宿主机任意目录暴露给 Agent。

如果使用 Docker，应通过只读 Volume 或只读挂载提供研究文件。

如果采用 macOS 本机进程执行，必须说明当前隔离措施的实际安全边界；仅使用 `chmod` 或 Prompt 限制不能被描述为强安全沙箱。

对无法提供可靠只读隔离的执行方式，必须明确报告风险，不得宣称已满足强隔离要求。

# 十四、Agent 执行结果持久化

Agent 执行完成后必须写入 MySQL。

执行流程：

```text
创建 research_task
       |
       v
创建 agent_execution
       |
       v
更新任务 RUNNING
       |
       v
调用 pi_agent_rust
       |
       v
接收最终结果
       |
       v
更新 agent_execution
       |
       v
更新 research_task
       |
       v
提交事务
```

要求：

1. Agent 最终输出必须保存到 agent_execution.output_content。
2. 错误信息必须保存到 error_message。
3. 保存开始时间、结束时间和耗时。
4. 保存执行状态。
5. 更新任务最终状态。
6. 数据库失败时不能错误地向用户报告成功。
7. 状态更新必须具有幂等性。
8. 不得在数据库事务中长时间等待 Agent 执行。

建议先完成 Agent 执行，再使用短事务保存结果和更新任务状态。

# 十五、异常和超时管理

至少覆盖以下情况：

| 场景 | 预期处理 |
|---|---|
| pi 命令不存在 | 任务 FAILED，记录错误 |
| API Key 未配置 | 明确报告配置错误 |
| 模型 API 调用失败 | 任务 FAILED |
| RPC 消息格式错误 | 任务 FAILED |
| stdout 提前关闭 | 任务 FAILED |
| stderr 大量输出 | 不阻塞进程 |
| pi 进程异常退出 | 任务 FAILED |
| 任务执行超时 | 终止子进程，状态 TIMEOUT |
| 用户主动取消 | 终止子进程，状态 CANCELLED |
| 线程池拒绝任务 | 不产生虚假 QUEUED 状态 |
| MySQL 写入失败 | 记录失败并触发必要的补偿处理 |
| Spring Boot 关闭 | 尝试清理正在运行的子进程 |

必须保证任何执行路径最终都能收敛到明确状态。

# 十六、REST API

第一阶段至少提供：

## 项目接口

```http
POST   /api/projects
GET    /api/projects
GET    /api/projects/{id}
PUT    /api/projects/{id}
DELETE /api/projects/{id}
```

## 任务接口

```http
POST /api/research/tasks
GET  /api/research/tasks
GET  /api/research/tasks/{id}
POST /api/research/tasks/{id}/cancel
```

## 健康检查

```http
GET /actuator/health
```

任务详情接口必须返回：

- 任务 ID。
- 项目 ID。
- 任务问题。
- 任务状态。
- 创建时间。
- 开始时间。
- 结束时间。
- Agent 执行记录。
- 最终结果。
- 错误信息。

接口响应结构统一。

参数错误必须返回明确的错误码和错误信息。

# 十七、测试要求

不能只通过 Maven 编译就宣布功能完成。

每个模块完成后都要进行测试。

## 17.1 单元测试

至少包括：

- ProjectServiceTest。
- ProjectPathValidatorTest。
- TaskServiceTest。
- TaskStateManagerTest。
- PiRpcEventParserTest。
- PiRpcClientTest。
- PiProcessManagerTest。
- PiAgentExecutorTest。

## 17.2 Runtime 测试

不要让自动化测试依赖真实模型 API。

创建一个 Mock Pi RPC 子进程或测试脚本，模拟：

1. 正常启动。
2. 正常接收请求。
3. 返回中间事件。
4. 返回最终结果。
5. 返回 RPC 错误。
6. 输出非法 JSON。
7. 提前关闭 stdout。
8. 大量输出 stderr。
9. 非零退出码。
10. 永不结束。
11. 接收取消请求。
12. 超时后被终止。

通过这些测试验证 Java Runtime 的进程管理和协议解析能力。

## 17.3 数据库集成测试

使用 MySQL 8 测试：

- 项目新增、修改、查询、删除。
- 任务创建。
- 任务状态更新。
- Agent 执行结果保存。
- 失败状态保存。
- 并发状态更新。

如果使用 Testcontainers，必须保证本地没有 Docker 时能够明确跳过或提示，而不是把环境缺失误判为代码缺陷。

## 17.4 真实模型调用测试

真实 pi_agent_rust 测试单独作为 Smoke Test。

要求：

- 使用真实配置的模型 Provider。
- 不在代码中硬编码 API Key。
- 通过环境变量读取凭证。
- 使用简单研究问题。
- 验证最终输出是否写入 MySQL。

必须区分：

- 单元测试通过。
- 集成测试通过。
- 真实模型调用通过。

三者不能混为一谈。

# 十八、Docker Compose

第一阶段提供：

```text
docker-compose.yml
.env.example
backend/Dockerfile
```

服务：

- MySQL 8。
- Redis 7。
- Spring Boot。

pi_agent_rust 的安装方式必须根据锁定版本和目标平台确定。

不能假设某个旧版本的安装脚本仍然适用于当前版本。

不能将 API Key 写入镜像。

数据库和 Redis 的端口默认只绑定本机。

如果 Docker 环境需要访问项目文件，必须显式配置允许挂载的工作区，并确保只读。

# 十九、开发实施顺序

必须按以下批次实施。

**禁止一次性生成全部模块代码。**

## Batch 0：工程检查和设计确认

完成：

- 工程目录检查。
- 环境检查。
- Maven 结构设计。
- 模块依赖图。
- pi_agent_rust 版本确认。
- RPC 官方协议核对。
- 数据库设计。

输出实施计划，等待确认后再进入代码修改。

## Batch 1：Maven 基础工程

完成：

- 根 pom.xml。
- 所有模块 pom.xml。
- 模块目录结构。
- Spring Boot 启动模块。
- application.yml。
- 基础公共类。
- 数据库和 Redis 配置。
- Maven 编译。

验收：

```bash
mvn clean package -DskipTests
```

必须成功。

然后运行：

```bash
mvn test
```

## Batch 2：数据库和基础业务模块

完成：

- MySQL 初始化 SQL。
- 四个核心 Entity。
- 四个 Mapper。
- Repository 实现。
- Project CRUD。
- Task 创建和查询。
- Task 状态管理。
- 单元测试。
- 数据库集成测试。

验收：

- 数据库初始化成功。
- 项目 CRUD 正常。
- 任务创建和查询正常。
- 状态更新正常。

## Batch 3：Pi RPC Runtime

完成：

- 官方协议确认文档。
- PiRpcClient。
- PiRpcEventParser。
- PiProcessManager。
- PiAgentExecutor。
- 超时处理。
- 取消处理。
- 进程异常退出处理。
- stdout/stderr 分离处理。
- Mock RPC 测试。

验收：

- Java 能启动 pi_agent_rust。
- 能发送 RPC 请求。
- 能接收并解析事件。
- 能识别最终结果。
- 能正常取消进程。
- 能处理超时和异常退出。

## Batch 4：任务异步执行整合

完成：

- 有界线程池。
- TaskExecutor。
- Agent 执行调度。
- 任务状态持久化。
- 最终结果保存。
- 应用关闭时清理子进程。
- 启动恢复机制。
- 完整异常处理。

验收：

- REST 请求不等待 Agent 执行结束。
- 任务可以异步运行。
- 可以查询实时持久化状态。
- 最终结果写入 MySQL。

## Batch 5：第一阶段端到端验收

启动 MySQL、Redis、Spring Boot。

使用真实 pi_agent_rust 和模型 API 执行一次真实任务。

示例：

```bash
curl -X POST http://localhost:8080/api/research/tasks \
  -H "Content-Type: application/json" \
  -d '{
    "projectId": 1,
    "taskName": "AIRP 技术研究测试",
    "question": "请简要解释 Java 17 的主要特性，并给出适合 Spring Boot 项目的建议。",
    "agentType": "PROJECT_ANALYST",
    "timeoutSeconds": 300
  }'
```

然后查询：

```bash
curl http://localhost:8080/api/research/tasks/{taskId}
```

必须验证：

1. HTTP 请求成功返回任务 ID。
2. research_task 创建成功。
3. 任务进入 QUEUED 或 RUNNING。
4. Spring Boot 成功启动 pi_agent_rust。
5. pi_agent_rust 成功调用模型。
6. Agent 返回最终结果。
7. agent_execution 保存最终结果。
8. research_task 更新为 SUCCEEDED。
9. 查询接口能够读取数据库中的结果。

只有以上全部通过，才算第一阶段验收成功。

# 二十、Cursor 开发纪律

整个开发过程中必须遵守：

1. 一次只实施一个 Batch。
2. 每个 Batch 开始前，列出本批次要修改的文件。
3. 每完成一个模块，立即执行 Maven 编译。
4. 每完成一个功能，立即运行对应测试。
5. 编译失败必须先修复，不能继续堆叠代码。
6. 不得用伪代码代替核心实现。
7. 不得创建大量空类来假装完成模块。
8. 不得省略异常处理。
9. 不得把中间 Agent 输出误认为最终结果。
10. 不得在 Controller 中运行耗时任务。
11. 不得把 API Key 写入源码。
12. 不得修改原始研究项目文件。
13. 不得擅自升级技术栈版本。
14. 不得在没有验证的情况下声称 RPC 兼容。
15. 所有配置必须有清晰的默认值和环境变量说明。
16. 所有核心代码必须有必要的中文注释。
17. 代码必须遵循单一职责原则。
18. 不得为了快速通过编译而删除必要功能。
19. 不能只报告成功，必须提供实际执行的命令及结果。
20. 发现设计问题时，先说明问题和修改建议，再实施。

# 二十一、每个 Batch 的交付报告

每批完成后，必须按以下格式汇报：

## 1. 本批完成内容

列出完成的功能。

## 2. 修改文件

列出新增、修改、删除的文件及用途。

## 3. Maven 编译结果

提供真实执行的命令和结果。

## 4. 测试结果

列出测试名称、通过数量、失败数量。

## 5. 遗留问题

明确哪些功能尚未完成，哪些存在风险。

## 6. 下一批计划

说明下一批准备做什么。

不得将未完成的功能标记为已完成。

# 二十二、最终验收标准

第一阶段最终必须具备：

- 可编译的 Maven 多模块工程。
- 可启动的 Spring Boot 应用。
- 可初始化的 MySQL 数据库。
- 可运行的 Redis 配置。
- 项目 CRUD。
- 任务创建和查询。
- 任务状态管理。
- PiRpcClient。
- PiProcessManager。
- PiAgentExecutor。
- Agent 超时和取消。
- 进程退出及异常处理。
- stdout/stderr 分离。
- Agent 最终结果持久化。
- 项目原始文件只读保护。
- 完整 REST API。
- 自动化测试。
- Docker Compose 基础部署配置。
- 真实模型调用验收记录。

**在第一阶段验收成功之前，不开始 Vue 3 页面开发，不实现完整多 Agent 协作，不开发报告编辑器。**

现在开始执行 Batch 0：工程检查和设计确认。

先检查工程目录并输出实施计划，不要直接生成全部代码。# airp
