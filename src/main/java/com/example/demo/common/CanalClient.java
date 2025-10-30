package com.example.demo.common;

import com.alibaba.fastjson.JSONObject;
import com.alibaba.otter.canal.client.CanalConnector;
import com.alibaba.otter.canal.client.CanalConnectors;
import com.alibaba.otter.canal.protocol.CanalEntry;
import com.alibaba.otter.canal.protocol.Message;
import com.google.protobuf.InvalidProtocolBufferException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Component
public class CanalClient {

    private static final String KEY = "user:";
    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private BloomFilterService bloomFilterService;

    @EventListener(ApplicationReadyEvent.class)
    public void startCanalClient() {
        // 异步启动Canal客户端，避免阻塞主线程
        CompletableFuture.runAsync(this::runCanalClient);
    }

    public void runCanalClient() {
        // 创建单链接
        CanalConnector connector = CanalConnectors.newSingleConnector(
                new InetSocketAddress("localhost", 11111),
                "example",
                "",
                ""
        );
        // 批处理1000条
        int batchSize = 1000;
        // 计数器
        int emptyCount = 0;

        try {
            connector.connect();
            // 订阅t_user表
            connector.subscribe("spring.t_user");
            while (true) {
                Message message = connector.getWithoutAck(batchSize);
                long batchId = message.getId();
                int size = message.getEntries().size();
                if (batchId == -1 || size == 0) {
                    emptyCount++;
                    TimeUnit.SECONDS.sleep(1);
                } else {
                    emptyCount = 0;
                    // 结合布隆过滤器
                    processEntry(message.getEntries());
                    // 直接操作redis
                    // printEntry(message.getEntries());
                }
            }
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        } finally {
            connector.disconnect();
        }
    }

    private void processEntry(List<CanalEntry.Entry> entrys) {
        for (CanalEntry.Entry entry : entrys) {
            if (entry.getEntryType() == CanalEntry.EntryType.ROWDATA) {
                CanalEntry.RowChange rowChange = null;
                try {
                    rowChange = CanalEntry.RowChange.parseFrom(entry.getStoreValue());
                    bloomFilterService.handleRowChange(entry.getHeader(), rowChange);
                } catch (Exception e) {
                    System.out.println("解析RowChange失败");
                }
            }
        }
    }

    private void printEntry(List<CanalEntry.Entry> entrys) {
        for (CanalEntry.Entry entry : entrys) {
            if (entry.getEntryType() == CanalEntry.EntryType.TRANSACTIONBEGIN || entry.getEntryType() == CanalEntry.EntryType.TRANSACTIONEND) {
                continue;
            }
            CanalEntry.RowChange rowChage = null;
            try {
                rowChage = CanalEntry.RowChange.parseFrom(entry.getStoreValue());
            } catch (InvalidProtocolBufferException e) {
                throw new RuntimeException("ERROR ## parser of eromanga-event has an error , data:" + entry.toString(), e);
            }

            CanalEntry.EventType eventType = rowChage.getEventType();
            System.out.printf("================&gt; binlog[%s:%s] , name[%s,%s] , eventType : %s%n",
                    entry.getHeader().getLogfileName(), entry.getHeader().getLogfileOffset(),
                    entry.getHeader().getSchemaName(), entry.getHeader().getTableName(),
                    eventType);

            for (CanalEntry.RowData rowData : rowChage.getRowDatasList()) {
                if (eventType == CanalEntry.EventType.DELETE) {
                    delete(rowData.getBeforeColumnsList());
                } else if (eventType == CanalEntry.EventType.INSERT) {
                    insert(rowData.getAfterColumnsList());
                } else {
                    update(rowData.getAfterColumnsList());
                }
            }
        }
    }

    private void insert(List<CanalEntry.Column> columns) {
        JSONObject jsonObject = new JSONObject();
        for (CanalEntry.Column column : columns) {
            jsonObject.put(column.getName(),column.getValue());
        }
        redisTemplate.opsForValue().set(KEY + columns.get(0).getValue(),jsonObject.toJSONString());

    }

    private void delete(List<CanalEntry.Column> columns) {
        // 通过id删除
        redisTemplate.delete(columns.get(0).getValue());
    }

    private void update(List<CanalEntry.Column> columns) {
        JSONObject jsonObject = new JSONObject();
        for (CanalEntry.Column column : columns) {
            jsonObject.put(column.getName(),column.getValue());
        }
        redisTemplate.opsForValue().set(KEY + columns.get(0).getValue(),jsonObject.toJSONString());

    }
}
