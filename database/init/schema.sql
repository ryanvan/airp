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
    timeout_seconds INT NULL COMMENT '角色超时秒数，空则使用任务超时',
    max_retries INT NOT NULL DEFAULT 0 COMMENT '失败或超时后的额外重试次数',
    use_custom_prompt TINYINT NOT NULL DEFAULT 0 COMMENT '1 时架构研究使用 system_prompt',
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

CREATE TABLE IF NOT EXISTS research_workflow (
    task_id BIGINT NOT NULL COMMENT '研究任务',
    workflow_code VARCHAR(32) NOT NULL COMMENT 'SINGLE 或 ARCHITECTURE',
    created_at DATETIME(3) NOT NULL COMMENT '创建时间',
    PRIMARY KEY (task_id),
    CONSTRAINT fk_research_workflow_task FOREIGN KEY (task_id) REFERENCES research_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='研究任务使用的工作流';

CREATE TABLE IF NOT EXISTS research_workflow_step (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id BIGINT NOT NULL COMMENT '研究任务',
    agent_type VARCHAR(64) NOT NULL COMMENT '角色',
    step_group INT NOT NULL COMMENT '并行组，同组同时执行',
    step_status VARCHAR(32) NOT NULL COMMENT '步骤状态',
    execution_id VARCHAR(64) NULL COMMENT '对应执行记录',
    error_message TEXT NULL COMMENT '错误信息',
    started_at DATETIME(3) NULL COMMENT '开始时间',
    completed_at DATETIME(3) NULL COMMENT '结束时间',
    created_at DATETIME(3) NOT NULL COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_workflow_step_task_agent (task_id, agent_type),
    CONSTRAINT fk_workflow_step_task FOREIGN KEY (task_id) REFERENCES research_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='架构研究的角色步骤';

CREATE TABLE IF NOT EXISTS research_artifact (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id BIGINT NOT NULL COMMENT '研究任务',
    agent_type VARCHAR(64) NOT NULL COMMENT '产出角色',
    artifact_name VARCHAR(128) NOT NULL COMMENT '文件名',
    content_hash CHAR(64) NOT NULL COMMENT '正文 SHA-256',
    content LONGTEXT NOT NULL COMMENT 'Markdown 正文',
    created_at DATETIME(3) NOT NULL COMMENT '写入时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_research_artifact_task_name (task_id, artifact_name),
    CONSTRAINT fk_research_artifact_task FOREIGN KEY (task_id) REFERENCES research_task (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色交接的 Markdown 产物';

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

INSERT INTO research_agent (
    agent_code, agent_name, agent_type, system_prompt, model_provider, model_name, enabled, created_at, updated_at
)
SELECT seed.agent_code, seed.agent_name, seed.agent_type, seed.system_prompt, NULL, NULL, 1, CURRENT_TIMESTAMP(3), CURRENT_TIMESTAMP(3)
FROM (
    SELECT 'TECHNOLOGY_RESEARCHER' AS agent_code, '技术研究' AS agent_name, 'TECHNOLOGY_RESEARCHER' AS agent_type,
           '你是 Technology Researcher。根据仓库里的依赖确定技术名称，并用 web_fetch 核对公开网页。不要重写项目结构。' AS system_prompt
    UNION ALL
    SELECT 'ARCHITECTURE_REVIEWER', '架构审查', 'ARCHITECTURE_REVIEWER',
           '你是 Architecture Reviewer。阅读已有产物和项目副本，写出风险、评价和替代路径。'
    UNION ALL
    SELECT 'VERIFICATION_ENGINEER', '结论验证', 'VERIFICATION_ENGINEER',
           '你是 Verification Engineer。回到项目副本核对前面的结论，标明已证实或未证实。'
    UNION ALL
    SELECT 'REPORT_SYNTHESIZER', '报告汇总', 'REPORT_SYNTHESIZER',
           '你是 Report Synthesizer。只汇总已有产物，生成最终报告和 ADR。'
) AS seed
WHERE NOT EXISTS (
    SELECT 1 FROM research_agent existing WHERE existing.agent_code = seed.agent_code
);
