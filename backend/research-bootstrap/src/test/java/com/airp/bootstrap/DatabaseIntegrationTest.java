package com.airp.bootstrap;

import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.AgentType;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.ResearchTaskRepository;
import com.airp.project.service.ProjectService;
import com.airp.task.service.ResearchTaskService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class DatabaseIntegrationTest {

    @Test
    void persistsProjectTaskExecutionAndSerializesStatusUpdates() throws Exception {
        assumeTrue(DockerGate.available(), "本地没有可用的 Docker，跳过数据库集成测试");
        assumeTrue(commandExists("python3"), "没有 python3，跳过带 Mock RPC 的数据库集成测试");
        Path schema = schema();
        assumeTrue(Files.exists(schema), "找不到 schema.sql");
        try (MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4");
             GenericContainer<?> redis = new GenericContainer<>("redis:7").withExposedPorts(6379)) {
            // schema.sql 固定建库并切换到 airp，容器必须用同名库，否则 getJdbcUrl() 指到的 test 库里没有表。
            mysql.withDatabaseName("airp");
            mysql.withCopyFileToContainer(MountableFile.forHostPath(schema), "/docker-entrypoint-initdb.d/01-schema.sql");
            mysql.start();
            redis.start();
            Path workspace = Files.createTempDirectory("airp-it");
            Path projectDir = Files.createDirectories(workspace.resolve("project"));
            Files.writeString(projectDir.resolve("README.txt"), "sample");
            Path executable = mockExecutable(workspace);
            String jdbcUrl = mysql.getJdbcUrl();
            jdbcUrl = jdbcUrl + (jdbcUrl.contains("?") ? "&" : "?") + "allowPublicKeyRetrieval=true&useSSL=false";
            set("AIRP_DB_URL", jdbcUrl);
            set("AIRP_DB_USERNAME", mysql.getUsername());
            set("AIRP_DB_PASSWORD", mysql.getPassword());
            set("AIRP_REDIS_HOST", redis.getHost());
            set("AIRP_REDIS_PORT", String.valueOf(redis.getMappedPort(6379)));
            set("AIRP_WORKSPACE_ROOT", workspace.toString());
            set("AIRP_TEMP_ROOT", workspace.resolve("snapshots").toString());
            set("PI_AGENT_EXECUTABLE", executable.toString());
            set("PI_AGENT_VERSION", "0.9.0");
            set("AIRP_PI_REQUIRE_API_KEY", "false");
            SpringApplication application = new SpringApplication(AirpApplication.class);
            application.setWebApplicationType(WebApplicationType.NONE);
            try (ConfigurableApplicationContext context = application.run()) {
                ProjectService projects = context.getBean(ProjectService.class);
                ResearchProject project = projects.create("集成项目", projectDir.toString(), "描述");
                ResearchProject renamed = projects.update(project.id(), "集成项目-更新", projectDir.toString(), "新描述");
                assertEquals("集成项目-更新", renamed.projectName());

                ResearchTaskService tasks = context.getBean(ResearchTaskService.class);
                ResearchTask submitted = tasks.submit(project.id(), "冒烟", "请只回答最终结论四个字", AgentType.PROJECT_ANALYST, 30);
                ResearchTask finished = waitUntilTerminal(tasks, submitted.id());
                assertEquals(TaskStatus.SUCCEEDED, finished.taskStatus());
                assertEquals("最终结论", tasks.latestResult(submitted.id()).orElseThrow().finalOutput());

                projects.delete(project.id());
                assertEquals("sample", Files.readString(projectDir.resolve("README.txt")));
                assertTrue(projects.list(1, 20).records().stream().noneMatch(item -> item.id().equals(project.id())));

                ResearchTaskRepository repository = context.getBean(ResearchTaskRepository.class);
                ResearchProject another = projects.create("并发", projectDir.toString(), null);
                ResearchTask racing = repository.insert(new ResearchTask(
                        null, another.id(), "并发", "问题", TaskStatus.RUNNING, 0, AgentType.PROJECT_ANALYST,
                        30, null, java.time.LocalDateTime.now(), null, java.time.LocalDateTime.now(),
                        java.time.LocalDateTime.now(), 0));
                AtomicInteger wins = new AtomicInteger();
                CountDownLatch start = new CountDownLatch(1);
                Thread left = new Thread(() -> race(repository, racing.id(), TaskStatus.SUCCEEDED, start, wins));
                Thread right = new Thread(() -> race(repository, racing.id(), TaskStatus.FAILED, start, wins));
                left.start();
                right.start();
                start.countDown();
                left.join();
                right.join();
                assertEquals(1, wins.get());
            } finally {
                clear("AIRP_DB_URL", "AIRP_DB_USERNAME", "AIRP_DB_PASSWORD", "AIRP_REDIS_HOST", "AIRP_REDIS_PORT",
                        "AIRP_WORKSPACE_ROOT", "AIRP_TEMP_ROOT", "PI_AGENT_EXECUTABLE", "PI_AGENT_VERSION",
                        "AIRP_PI_REQUIRE_API_KEY");
            }
        }
    }

    private static void race(ResearchTaskRepository repository, Long id, TaskStatus target,
                             CountDownLatch start, AtomicInteger wins) {
        try {
            start.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        int updated = repository.compareAndSet(id, TaskStatus.RUNNING, target, null, false,
                null, false, java.time.LocalDateTime.now(), true, java.time.LocalDateTime.now());
        if (updated == 1) {
            wins.incrementAndGet();
        }
    }

    private static ResearchTask waitUntilTerminal(ResearchTaskService tasks, Long id) throws InterruptedException {
        ResearchTask current = tasks.get(id);
        for (int attempt = 0; attempt < 40 && !current.taskStatus().terminal(); attempt++) {
            Thread.sleep(250);
            current = tasks.get(id);
        }
        return current;
    }

    private static Path schema() {
        Path direct = Path.of("database", "init", "schema.sql");
        if (Files.exists(direct)) {
            return direct;
        }
        return Path.of("..", "..", "database", "init", "schema.sql");
    }

    private static Path mockExecutable(Path workspace) throws Exception {
        Path script = workspace.resolve("mock_pi.py");
        try (var input = DatabaseIntegrationTest.class.getClassLoader().getResourceAsStream("mock_pi.py")) {
            if (input == null) {
                Path runtimeCopy = Path.of("..", "research-runtime", "src", "test", "resources", "mock_pi.py");
                Files.copy(runtimeCopy, script);
            } else {
                Files.copy(input, script);
            }
        }
        Path wrapper = workspace.resolve("pi");
        Files.writeString(wrapper, "#!/bin/sh\n"
                + "if [ \"$1\" = \"--version\" ]; then\n"
                + "  printf '%s\\n' \"pi 0.9.0 (mock)\"\n"
                + "  exit 0\n"
                + "fi\n"
                + "exec python3 \"" + script + "\" \"$@\"\n");
        assertTrue(wrapper.toFile().setExecutable(true));
        return wrapper;
    }

    private static boolean commandExists(String command) throws Exception {
        Process process = new ProcessBuilder("which", command).start();
        return process.waitFor() == 0;
    }

    private static void set(String key, String value) {
        System.setProperty(key, value);
    }

    private static void clear(String... keys) {
        for (String key : keys) {
            System.clearProperty(key);
        }
    }
}
