package com.example.demo.service.Impl;

import cn.hutool.core.util.IdUtil;
import com.example.demo.common.DistributedLockFactory;
import com.example.demo.service.InventoryService;
import org.redisson.Redisson;
import org.redisson.api.RLock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class InventoryServiceImpl implements InventoryService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private DistributedLockFactory distributedLockFactory;

    @Autowired
    private Redisson redisson;

    @Value("${server.port}")
    private String port;

    /**
     * 单线程的锁实现，多线程会出现问题
     */
    Lock lock = new ReentrantLock();
    public String singleSale() {
        String message = "";
        lock.lock();
        try {
            message = getMessage();
        } finally {
            lock.unlock();
        }
        return message + "，服务器端口号"+ port;
    }


    /**
     * redis实现分布式锁
     * 使用setNX，但是无法满足可重入性
     */
    public String redisSetNXSale() {
        String message = "";
        String key = "redisDistributedLock";
        String uuidValue = IdUtil.simpleUUID()+":"+Thread.currentThread().getId();
        // 添加过期时间避免死锁
        // 使用一个命令保证原子性
        while (Boolean.FALSE.equals(stringRedisTemplate.opsForValue().setIfAbsent(key, uuidValue, 30, TimeUnit.SECONDS))) {
            // 间隔重试
            try { TimeUnit.MICROSECONDS.sleep(20); } catch (Exception e) { e.printStackTrace(); }
        }
        try {
            message = getMessage();
        } finally {
            // 只能删除自己的锁
            // 使用Lua脚本保证原子性
            String lusScript =
                    "if redis.call('get',KEYS[1]) == ARGV[1] then " +
                            "return redis.call('del',KEYS[1]) " +
                    "else " +
                            "return 0 " +
                    "end";
            stringRedisTemplate.execute(new DefaultRedisScript<>(lusScript, Boolean.class), List.of(key),uuidValue);
        }
        return message + "，服务器端口号"+ port;
    }

    /**
     * 自建redis分布式锁
     *
     */
    public String developedDistributedLockSale() {
        String message = "";
        Lock redisLock = distributedLockFactory.getDistributedLock("redis");
        redisLock.lock();
        try {
            message = getMessage();
        } finally {
            redisLock.unlock();
        }
        return message + "，服务器端口号"+ port;
    }


    @Override
    public String sale() {
        String message = "";
        RLock redissonLock = redisson.getLock("redisLock");
        redissonLock.lock();
        try {
            message = getMessage();
        } finally {
            // 判断有锁并且是自己的
            if (redissonLock.isLocked() && redissonLock.isHeldByCurrentThread()){
                redissonLock.unlock();
            }
        }
    }

    private String getMessage() {
        //查询库存信息
        String result = stringRedisTemplate.opsForValue().get("inventoryNum");
        //判断库存
        int inventoryNumber  = result == null ? 0 : Integer.parseInt(result);
        if (inventoryNumber > 0) {
            stringRedisTemplate.opsForValue().set("inventoryNum",String.valueOf(--inventoryNumber));
            return "成功卖出一个商品，剩余数量：" + inventoryNumber;
        } else{
            return "没有库存";
        }
    }


}
