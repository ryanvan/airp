package com.airp.model.enums;

/**
 * 研究角色。SINGLE 工作流只用 PROJECT_ANALYST。
 * ARCHITECTURE 工作流按 {@link com.airp.model.workflow.ArchitectureWorkflow} 的分组使用全部角色。
 * @author ryanvan
 */
public enum AgentType {
    PROJECT_ANALYST,
    TECHNOLOGY_RESEARCHER,
    ARCHITECTURE_REVIEWER,
    VERIFICATION_ENGINEER,
    REPORT_SYNTHESIZER
}
