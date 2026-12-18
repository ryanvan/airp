# AIRP 第一阶段架构

后端使用 JDK 21、Spring Boot 3.4 和 Maven 多模块。HTTP 线程只创建任务并把它放进有界线程池，pi 进程在池线程里启动。

执行链路：

1. `POST /api/research/tasks` 写入 `research_task`，状态从 `PENDING` 变为 `QUEUED`。
2. 线程池满时任务写成 `FAILED`，接口返回 503，不会假装已经排队。
3. 执行前把项目复制到临时目录，并尽量去掉写权限。pi 的工作目录是这份副本。
4. `PiProcessManager` 用参数数组启动锁定版本的 `pi --mode rpc`。stdout 和 stderr 分开读。
5. 只有 `agent_end` 里的助手文本写入 `agent_execution.output_content`。`text_delta` 只作为中间事件。
6. 结果用短事务写回。数据库写失败会再尝试把任务记成失败。

## 文件隔离的真实边界

本机直接启动 Java 进程时，子进程和 AIRP 是同一个系统用户。默认只启用 `read`、`grep`、`find`、`ls`，并用 `--no-implicit-tools` 挡住其余内置工具。副本目录会去掉写权限，但这不能阻止进程自己 `chmod` 或访问用户主目录。这不是强安全沙箱。

Docker Compose 把研究工作区以只读卷挂到 `/workspaces`。容器里仍然没有附带 pi 二进制，因为 0.9.0 的安装包按操作系统和 CPU 架构区分，不能把 macOS arm64 的 `pi` 放进 Linux 镜像。

## 启动恢复

应用启动时，把遗留的 `PENDING`、`QUEUED`、`RUNNING`、`CANCEL_REQUESTED` 任务和未结束的执行记录写成 `FAILED`，原因是“服务中断，遗留任务无法恢复”。

## 构建

Maven 必须使用 JDK 21。当前机器上 Maven 默认可能指向更高版本的 JDK，需要先指定：

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
mvn test
```
