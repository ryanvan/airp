package com.airp.infrastructure.persistence.mapper;

import com.airp.infrastructure.persistence.entity.AgentExecutionEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AgentExecutionMapper extends BaseMapper<AgentExecutionEntity> {

    @Update("""
            UPDATE agent_execution
            SET execution_status = #{nextStatus},
                output_content = #{outputContent},
                error_message = #{errorMessage},
                process_id = #{processId},
                session_id = #{sessionId},
                started_at = #{startedAt},
                completed_at = #{completedAt},
                duration_ms = #{durationMs},
                updated_at = #{updatedAt}
            WHERE execution_id = #{executionId}
              AND execution_status = #{expectedStatus}
            """)
    int updateResult(@Param("executionId") String executionId,
                     @Param("expectedStatus") String expectedStatus,
                     @Param("nextStatus") String nextStatus,
                     @Param("outputContent") String outputContent,
                     @Param("errorMessage") String errorMessage,
                     @Param("processId") Long processId,
                     @Param("sessionId") String sessionId,
                     @Param("startedAt") LocalDateTime startedAt,
                     @Param("completedAt") LocalDateTime completedAt,
                     @Param("durationMs") Long durationMs,
                     @Param("updatedAt") LocalDateTime updatedAt);

    @Update("""
            UPDATE agent_execution
            SET execution_status = 'FAILED',
                error_message = #{reason},
                completed_at = #{completedAt},
                updated_at = #{completedAt}
            WHERE execution_status IN ('PENDING', 'RUNNING')
            """)
    int failUnfinished(@Param("reason") String reason, @Param("completedAt") LocalDateTime completedAt);
}
