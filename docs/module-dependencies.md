# 模块依赖

依赖只能从下表右侧指向左侧，禁止反过来，也禁止循环。

| 模块 | 允许依赖 |
|---|---|
| research-common | 无业务模块 |
| research-model | research-common |
| research-infrastructure | common、model |
| research-runtime | common、model |
| research-agent | common、model、runtime |
| research-project | common、model |
| research-report | common、model |
| research-task | common、model、agent、report |
| research-web | common、model、project、task |
| research-bootstrap | 以上全部，并负责装配 |

`research-model` 不依赖 MyBatis 和 Spring Web。`research-runtime` 不依赖 Controller。Controller 只调用项目服务和任务服务，不调用 `PiRpcClient`。数据库实现不依赖业务 Service。Redis 锁和 MyBatis 实现都在 infrastructure，由 bootstrap 放到同一个 Spring 容器里。

验收命令：

```bash
mvn -pl backend/research-bootstrap -am dependency:tree
```
