package com.airp.model.repo;

/**
 * 任务执行锁。数据库条件更新才是最终互斥，锁只是减少重复进入执行器的次数。
 */
public interface TaskLock {

    boolean tryLock(long taskId);

    void unlock(long taskId);
}
