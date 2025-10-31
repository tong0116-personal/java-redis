package com.example.demo.common;

import cn.hutool.core.util.IdUtil;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.locks.Lock;

@Component
public class DistributedLockFactory {

    private final StringRedisTemplate stringRedisTemplate;
    private final String uuid;

    public DistributedLockFactory(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.uuid = IdUtil.simpleUUID();
    }

    public Lock getDistributedLock(String lockType) {

        switch (lockType) {
            case "redis":
                return new RedisDistributedLock(stringRedisTemplate, "redisLock",uuid);
            case "mysql":
                // TODO
                return null;
            default:
                return null;
        }
    }
}
