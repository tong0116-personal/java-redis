package com.example.demo.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;

public class RedisDistributedLock implements Lock {
    private final StringRedisTemplate stringRedisTemplate;
    private final String lockName;
    private final String UUIDValue;
    private final long expireTime;

    private static final DefaultRedisScript<Boolean> LOCK_SCRIPT;
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;
    private static final DefaultRedisScript<Boolean> RENEW_SCRIPT;
    static {
        LOCK_SCRIPT = new DefaultRedisScript<>();
        LOCK_SCRIPT.setScriptText(
                "if redis.call('exists',KEYS[1]) == 0 then or redis.call('hexists',KEYS[1],ARGV[1]) == 1)" +
                        "redis.call('hincrby',KEYS[1],ARGV[1],1) " +
                        "redis.call('expire',KEYS[1],ARGV[2]) " +
                        "return 1 " +
                "else " +
                        "return 0 " +
                "end"
        );
        LOCK_SCRIPT.setResultType(Boolean.class);

        RENEW_SCRIPT = new DefaultRedisScript<>();
        RENEW_SCRIPT.setScriptText(
                "redis.call('hexists',KEYS[1],ARGV[1]) == 1 then " +
                        "return redis.call('expire',KEYS[1],ARGV[2]) " +
                "else " +
                        "return 0 " +
                "end"
        );
        RENEW_SCRIPT.setResultType(Boolean.class);

        UNLOCK_SCRIPT = new DefaultRedisScript<>();
        UNLOCK_SCRIPT.setScriptText(
                "if redis.call('hexists',KEYS[1],ARGV[1]) == 0 then " +
                        "return nil " +
                "elseif redis.call('hincrby',KEYS[1],ARGV[1],-1) == 0 then " +
                        "return redis.call('del',KEYS[1]) " +
                "else " +
                        "return 0 " +
                "end"
        );
        UNLOCK_SCRIPT.setResultType(Long.class);
    }
    public RedisDistributedLock(StringRedisTemplate stringRedisTemplate, String lockName, String uuidValue) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.lockName = lockName;
        this.UUIDValue = uuidValue+":"+Thread.currentThread().getId();;
        this.expireTime = 30L;
    }

    @Override
    public void lock() {
        if (!tryLock()) {
            // 获取失败的处理
            System.out.println("获取锁失败");
        }
    }

    @Override
    public boolean tryLock() {
        return tryLock(-1L,TimeUnit.SECONDS);
    }

    @Override
    public boolean tryLock(long time, TimeUnit unit) {

        if (time < 0) {
            while (!stringRedisTemplate.execute(LOCK_SCRIPT, List.of(lockName),UUIDValue,String.valueOf(expireTime))) {
                try {
                    TimeUnit.MICROSECONDS.sleep(60);
                } catch (InterruptedException e) {
                    throw new RuntimeException(e);
                }
            }
            renewExpire();
            return true;
        }
        return false;
    }

    private void renewExpire() {
        new Timer().schedule(
                new TimerTask() {
                    @Override
                    public void run() {
                        if (stringRedisTemplate.execute(RENEW_SCRIPT, List.of(lockName),UUIDValue,String.valueOf(expireTime))) {
                            renewExpire();
                        }
                    }
                },(this.expireTime *1000)/3
        );
    }

    @Override
    public void unlock() {
        long result = stringRedisTemplate.execute(UNLOCK_SCRIPT, List.of(lockName), UUIDValue);
        if (result == 0) {
            System.out.println("Lock reentrant count decreased");
        } else if (result == 1) {
            System.out.println("Lock fully released");
        } else {
            throw new IllegalMonitorStateException("Lock not owned by current thread");
        }
    }

    @Override
    public void lockInterruptibly() throws InterruptedException {

    }

    @Override
    public Condition newCondition() {
        return null;
    }
}
