package com.airp.bootstrap.config;

import com.airp.agent.service.WorkspaceLocation;
import com.airp.project.security.WorkspacePolicy;
import com.airp.runtime.executor.PiAgentExecutor;
import com.airp.runtime.process.PiProcessManager;
import com.airp.runtime.process.PiRuntimeSettings;
import com.airp.runtime.workspace.ReadOnlyWorkspacePreparer;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author ryanvan
 */
@Configuration
public class AirpRuntimeConfiguration {

    @Bean
    public WorkspacePolicy workspacePolicy(AirpProperties properties) {
        return () -> List.copyOf(properties.getWorkspace().getAllowedRoots());
    }

    @Bean
    public WorkspaceLocation workspaceLocation(AirpProperties properties) {
        return new WorkspaceLocation(Path.of(properties.getWorkspace().getTempRoot()));
    }

    @Bean
    public PiRuntimeSettings piRuntimeSettings(AirpProperties properties) {
        AirpProperties.Pi pi = properties.getPi();
        return new PiRuntimeSettings(
                pi.getVersion(),
                pi.getExecutable(),
                Math.max(1, pi.getMaxProcesses()),
                Duration.ofSeconds(Math.max(1, pi.getAbortGraceSeconds())),
                pi.isNoTools(),
                pi.getProvider(),
                pi.getModel(),
                pi.isRequireApiKey()
        );
    }

    @Bean(destroyMethod = "shutdown")
    public PiProcessManager piProcessManager(PiRuntimeSettings settings) {
        return new PiProcessManager(settings.maxProcesses());
    }

    @Bean
    public ReadOnlyWorkspacePreparer readOnlyWorkspacePreparer() {
        return new ReadOnlyWorkspacePreparer();
    }

    @Bean
    public PiAgentExecutor piAgentExecutor(PiProcessManager processManager,
                                           PiRuntimeSettings settings,
                                           ObjectMapper objectMapper,
                                           Environment environment) {
        return new PiAgentExecutor(processManager, settings, objectMapper, environment.getProperty("PI_API_KEY"));
    }

    @Bean(destroyMethod = "shutdown")
    public ThreadPoolExecutor researchTaskExecutor(AirpProperties properties) {
        AirpProperties.Task.Pool pool = properties.getTask().getPool();
        int core = Math.max(1, pool.getCoreSize());
        int max = Math.max(core, pool.getMaxSize());
        int queueCapacity = Math.max(1, pool.getQueueCapacity());
        AtomicInteger sequence = new AtomicInteger();
        return new ThreadPoolExecutor(
                core,
                max,
                60,
                TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueCapacity),
                runnable -> {
                    Thread thread = new Thread(runnable);
                    thread.setName("airp-task-" + sequence.incrementAndGet());
                    return thread;
                },
                new ThreadPoolExecutor.AbortPolicy()
        );
    }
}
