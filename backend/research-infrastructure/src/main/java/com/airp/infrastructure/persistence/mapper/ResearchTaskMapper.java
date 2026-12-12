package com.airp.infrastructure.persistence.mapper;

import com.airp.infrastructure.persistence.entity.ResearchTaskEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface ResearchTaskMapper extends BaseMapper<ResearchTaskEntity> {

    @Update("""
            UPDATE research_task
            SET task_status = #{nextStatus},
                error_message = CASE WHEN #{setError} = 1 THEN #{errorMessage} ELSE error_message END,
                started_at = CASE WHEN #{setStartedAt} = 1 THEN #{startedAt} ELSE started_at END,
                completed_at = CASE WHEN #{setCompletedAt} = 1 THEN #{completedAt} ELSE completed_at END,
                updated_at = #{updatedAt},
                version = version + 1
            WHERE id = #{id}
              AND task_status = #{expectedStatus}
            """)
    int compareAndSet(@Param("id") Long id,
                      @Param("expectedStatus") String expectedStatus,
                      @Param("nextStatus") String nextStatus,
                      @Param("errorMessage") String errorMessage,
                      @Param("setError") int setError,
                      @Param("startedAt") LocalDateTime startedAt,
                      @Param("setStartedAt") int setStartedAt,
                      @Param("completedAt") LocalDateTime completedAt,
                      @Param("setCompletedAt") int setCompletedAt,
                      @Param("updatedAt") LocalDateTime updatedAt);

    @Update("""
            UPDATE research_task
            SET task_status = 'FAILED',
                error_message = #{reason},
                completed_at = #{completedAt},
                updated_at = #{completedAt},
                version = version + 1
            WHERE task_status IN ('PENDING', 'QUEUED', 'RUNNING', 'CANCEL_REQUESTED')
            """)
    int failUnfinished(@Param("reason") String reason, @Param("completedAt") LocalDateTime completedAt);
}
