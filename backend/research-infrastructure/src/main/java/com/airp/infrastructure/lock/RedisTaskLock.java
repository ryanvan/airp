package com.airp.infrastructure.lock;

import com.airp.model.repo.TaskLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

import java.time.Duration;

/**
 * Redis 锁失败时放行，由数据库条件更新保证同一个任务只有一个执行者能进入 RUNNING。
 */
@Repository
public class RedisTaskLock implements TaskLock {

    private static final Logger log = LoggerFactory.getLogger(RedisTaskLock.class);
    private static final Duration TTL = Duration.ofHours(6);

    private final StringRedisTemplate redis;

    public RedisTaskLock(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean tryLock(long taskId) {
        try {
            Boolean locked = redis.opsForValue().setIfAbsent(key(taskId), "1", TTL);
            return Boolean.TRUE.equals(locked);
        } catch (RuntimeException ex) {
            log.warn("Redis 加锁失败，改为仅依赖数据库条件更新。taskId={} cause={}", taskId, ex.toString());
            return true;
        }
    }

    @Override
    public void unlock(long taskId) {
        try {
            redis.delete(key(taskId));
        } catch (RuntimeException ex) {
            log.warn("Redis 解锁失败。taskId={} cause={}", taskId, ex.toString());
        }
    }

    private static String key(long taskId) {
        return "airp:task:lock:" + taskId;
    }
}
