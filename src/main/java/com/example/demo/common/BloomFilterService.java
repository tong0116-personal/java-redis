package com.example.demo.common;

import com.alibaba.otter.canal.protocol.CanalEntry;
import com.example.demo.entity.UserEntity;
import com.example.demo.repository.UserRepository;
import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnels;
import jakarta.annotation.PostConstruct;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class BloomFilterService {

    private final Map<String, BloomFilter<String>> tableBloomFilterMap = new ConcurrentHashMap<>();
    private final BloomFilter<String> userBloomFilter;
    private final UserRepository userRepository;
    private RedisTemplate<String, Object> redisTemplate;

    private static final String USER_KEY = "user:";

    public BloomFilterService(UserRepository userRepository,
                              RedisTemplate<String, Object> redisTemplate) {
        this.userRepository = userRepository;
        this.redisTemplate = redisTemplate;
        this.userBloomFilter = BloomFilter.create(
                Funnels.stringFunnel(StandardCharsets.UTF_8),
                1000,
                0.03
        );
        tableBloomFilterMap.put("t_user",userBloomFilter);
    }

    /**
     存在判断
     */
    public boolean mightExist(String tableName, String key) {
        return tableBloomFilterMap.get(tableName).mightContain(key);
    }

    /**
     添加白名单
     */
    public void put(String tableName, String key) {
        tableBloomFilterMap.get(tableName).put(key);
    }

    /**
     批量添加白名单
     */
    public void putAll(String tableName, List<String> keys) {
        keys.forEach(key -> tableBloomFilterMap.get(tableName).put(key));
    }

    /**
     处理行变更
     */
    public void handleRowChange(CanalEntry.Header header, CanalEntry.RowChange rowChange) {
        String tableName = header.getTableName();
        CanalEntry.EventType eventType = rowChange.getEventType();
        for (CanalEntry.RowData rowData : rowChange.getRowDatasList()) {
            switch (eventType) {
                case INSERT:
                    insertData(tableName,rowData.getAfterColumnsList());
                    break;
                case UPDATE:
                    updateData(tableName,rowData.getAfterColumnsList());
                    break;
                case DELETE:
                    deleteData(tableName,rowData.getBeforeColumnsList());
                    break;
                default:
                    break;
            }
        }
    }

    @PostConstruct
    private void initUser() {
        List<Integer> userIdList = userRepository.getAllUserIds();
        userIdList.forEach(userId -> userBloomFilter.put(userId.toString()));
    }

    private void deleteData(String tableName, List<CanalEntry.Column> columns) {
        if ("t_user".equals(tableName)) {
            String userId = getColumnValue(columns, "user_id");
            if (userId != null) {
                redisTemplate.delete(USER_KEY + userId);
            }
        }
    }

    private void updateData(String tableName, List<CanalEntry.Column> columns) {
        if ("t_user".equals(tableName)) {
            BloomFilter<String> userBloomFilter = tableBloomFilterMap.get(tableName);
            String userId = getColumnValue(columns, "user_id");
            if (userId != null) {
                // 1. 添加到布隆过滤器
                userBloomFilter.put(userId);
                // 2. 更新Redis
                updateRedisCache(userId);
            }
        }
    }

    private void insertData(String tableName, List<CanalEntry.Column> columns) {
        if ("t_user".equals(tableName)) {
            BloomFilter<String> userBloomFilter = tableBloomFilterMap.get(tableName);
            String userId = getColumnValue(columns, "user_id");
            if (userId != null) {
                // 1. 添加到布隆过滤器
                userBloomFilter.put(userId);
                // 2. 更新Redis
                updateRedisCache(userId);
            }
        }
    }

    private void updateRedisCache(String userId) {
        try {
            // 重新检索，获取最新的数据
            UserEntity user = userRepository.selectUserByUserId(userId);
            if (user != null) {
                String key = USER_KEY + userId;
                redisTemplate.opsForValue().set(key,user);
            }
        } catch (Exception e) {
            System.out.println("更新Redis失败");
        }
    }

    private String getColumnValue(List<CanalEntry.Column> columns, String columnName) {
        return columns.stream()
                .filter(column -> columnName.equals(column.getName()))
                .map(CanalEntry.Column::getValue)
                .findFirst()
                .orElse(null);
    }

}
