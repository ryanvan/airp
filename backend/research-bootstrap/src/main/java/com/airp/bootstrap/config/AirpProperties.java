package com.airp.bootstrap.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "airp")
public class AirpProperties {

    private final Workspace workspace = new Workspace();
    private final Task task = new Task();
    private final Pi pi = new Pi();

    public Workspace getWorkspace() {
        return workspace;
    }

    public Task getTask() {
        return task;
    }

    public Pi getPi() {
        return pi;
    }

    public static class Workspace {
        private List<String> allowedRoots = new ArrayList<>();
        private String tempRoot = System.getProperty("java.io.tmpdir") + "/airp-agent-workspaces";

        public List<String> getAllowedRoots() {
            return allowedRoots;
        }

        public void setAllowedRoots(List<String> allowedRoots) {
            this.allowedRoots = allowedRoots;
        }

        public String getTempRoot() {
            return tempRoot;
        }

        public void setTempRoot(String tempRoot) {
            this.tempRoot = tempRoot;
        }
    }

    public static class Task {
        private final Pool pool = new Pool();
        private int defaultTimeoutSeconds = 300;

        public Pool getPool() {
            return pool;
        }

        public int getDefaultTimeoutSeconds() {
            return defaultTimeoutSeconds;
        }

        public void setDefaultTimeoutSeconds(int defaultTimeoutSeconds) {
            this.defaultTimeoutSeconds = defaultTimeoutSeconds;
        }

        public static class Pool {
            private int coreSize = 2;
            private int maxSize = 4;
            private int queueCapacity = 20;

            public int getCoreSize() {
                return coreSize;
            }

            public void setCoreSize(int coreSize) {
                this.coreSize = coreSize;
            }

            public int getMaxSize() {
                return maxSize;
            }

            public void setMaxSize(int maxSize) {
                this.maxSize = maxSize;
            }

            public int getQueueCapacity() {
                return queueCapacity;
            }

            public void setQueueCapacity(int queueCapacity) {
                this.queueCapacity = queueCapacity;
            }
        }
    }

    public static class Pi {
        private String version = "0.9.0";
        private String executable = "pi";
        private boolean rpcMode = true;
        private int maxProcesses = 2;
        private int abortGraceSeconds = 5;
        private boolean noTools = true;
        private String provider = "";
        private String model = "";
        private boolean requireApiKey = false;

        public String getVersion() {
            return version;
        }

        public void setVersion(String version) {
            this.version = version;
        }

        public String getExecutable() {
            return executable;
        }

        public void setExecutable(String executable) {
            this.executable = executable;
        }

        public boolean isRpcMode() {
            return rpcMode;
        }

        public void setRpcMode(boolean rpcMode) {
            this.rpcMode = rpcMode;
        }

        public int getMaxProcesses() {
            return maxProcesses;
        }

        public void setMaxProcesses(int maxProcesses) {
            this.maxProcesses = maxProcesses;
        }

        public int getAbortGraceSeconds() {
            return abortGraceSeconds;
        }

        public void setAbortGraceSeconds(int abortGraceSeconds) {
            this.abortGraceSeconds = abortGraceSeconds;
        }

        public boolean isNoTools() {
            return noTools;
        }

        public void setNoTools(boolean noTools) {
            this.noTools = noTools;
        }

        public String getProvider() {
            return provider;
        }

        public void setProvider(String provider) {
            this.provider = provider;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public boolean isRequireApiKey() {
            return requireApiKey;
        }

        public void setRequireApiKey(boolean requireApiKey) {
            this.requireApiKey = requireApiKey;
        }
    }
}
