CREATE DATABASE IF NOT EXISTS airp DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE airp;

CREATE TABLE IF NOT EXISTS research_project (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    project_name VARCHAR(128) NOT NULL COMMENT '项目名称',
    project_path VARCHAR(1024) NOT NULL COMMENT '规范化后的真实路径',
    path_hash CHAR(64) NOT NULL COMMENT '规范化路径的 SHA-256',
    project_description VARCHAR(2000) NULL COMMENT '项目描述',
    project_status VARCHAR(32) NOT NULL COMMENT '项目状态',
    created_at DATETIME(3) NOT NULL COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL COMMENT '更新时间',
    deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 未删除，1 已删除',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    active_path_hash CHAR(64) GENERATED ALWAYS AS (IF(deleted = 0, path_hash, NULL)) STORED COMMENT '未删除项目的路径哈希',
    PRIMARY KEY (id),
    UNIQUE KEY uk_research_project_active_path (active_path_hash),
    KEY idx_research_project_status (project_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='研究项目';

CREATE TABLE IF NOT EXISTS research_agent (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    agent_code VARCHAR(64) NOT NULL COMMENT 'Agent 编码',
    agent_name VARCHAR(128) NOT NULL COMMENT 'Agent 名称',
    agent_type VARCHAR(64) NOT NULL COMMENT 'Agent 类型',
    system_prompt TEXT NOT NULL COMMENT '系统提示词，不保存 API Key',
    model_provider VARCHAR(64) NULL COMMENT '模型提供方，为空时沿用 pi 自身配置',
    model_name VARCHAR(128) NULL COMMENT '模型名称',
    enabled TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用，0 停用',
    created_at DATETIME(3) NOT NULL COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_research_agent_code (agent_code),
    KEY idx_research_agent_type (agent_type, enabled)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='研究 Agent 配置';

CREATE TABLE IF NOT EXISTS research_task (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    project_id BIGINT NOT NULL COMMENT '项目 ID',
    task_name VARCHAR(128) NOT NULL COMMENT '任务名称',
    task_question VARCHAR(8000) NOT NULL COMMENT '研究问题',
    task_status VARCHAR(32) NOT NULL COMMENT '任务状态',
    priority INT NOT NULL DEFAULT 0 COMMENT '优先级',
    agent_type VARCHAR(64) NOT NULL COMMENT 'Agent 类型',
    timeout_seconds INT NOT NULL COMMENT '超时秒数',
    error_message TEXT NULL COMMENT '错误信息',
    started_at DATETIME(3) NULL COMMENT '开始时间',
    completed_at DATETIME(3) NULL COMMENT '结束时间',
    created_at DATETIME(3) NOT NULL COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL COMMENT '更新时间',
    version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    PRIMARY KEY (id),
    KEY idx_research_task_project (project_id, created_at),
    KEY idx_research_task_status (task_status),
    CONSTRAINT fk_research_task_project FOREIGN KEY (project_id) REFERENCES research_project (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='研究任务';

CREATE TABLE IF NOT EXISTS agent_execution (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id BIGINT NOT NULL COMMENT '任务 ID',
    agent_id BIGINT NOT NULL COMMENT 'Agent ID',
    execution_id VARCHAR(64) NOT NULL COMMENT '执行唯一标识',
    process_id BIGINT NULL COMMENT 'pi 子进程 ID',
    session_id VARCHAR(128) NULL COMMENT 'pi 会话 ID',
    execution_status VARCHAR(32) NOT NULL COMMENT '执行状态',
    input_content LONGTEXT NOT NULL COMMENT '输入问题',
    output_content LONGTEXT NULL COMMENT 'Agent 最终输出',
    error_message TEXT NULL COMMENT '错误信息',
    started_at DATETIME(3) NULL COMMENT '开始时间',
    completed_at DATETIME(3) NULL COMMENT '结束时间',
    duration_ms BIGINT NULL COMMENT '耗时毫秒',
    created_at DATETIME(3) NOT NULL COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_execution_id (execution_id),
    KEY idx_agent_execution_task (task_id, created_at),
    CONSTRAINT fk_agent_execution_task FOREIGN KEY (task_id) REFERENCES research_task (id),
    CONSTRAINT fk_agent_execution_agent FOREIGN KEY (agent_id) REFERENCES research_agent (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Agent 执行记录';

INSERT INTO research_agent (
    agent_code, agent_name, agent_type, system_prompt, model_provider, model_name, enabled, created_at, updated_at
)
SELECT
    'PROJECT_ANALYST',
    '项目分析助手',
    'PROJECT_ANALYST',
    '你是只读的技术研究助手。只根据问题给出分析结论，不要尝试修改项目文件。',
    NULL,
    NULL,
    1,
    CURRENT_TIMESTAMP(3),
    CURRENT_TIMESTAMP(3)
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM research_agent WHERE agent_code = 'PROJECT_ANALYST'
);
