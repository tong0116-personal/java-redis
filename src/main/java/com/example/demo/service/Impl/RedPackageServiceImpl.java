package com.example.demo.service.Impl;

import com.example.demo.request.RedPackageRequest;
import com.example.demo.response.RedPackageResponse;
import com.example.demo.service.RedPackageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class RedPackageServiceImpl implements RedPackageService {

    private static final String RED_PACKAGE_KEY = "redPackage:";
    private static final String RED_PACKAGE_CONSUMER_KEY = "redPackage:consumer:";

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public RedPackageResponse send(RedPackageRequest request) {

        BigDecimal[] amounts = splitRedPackage(new BigDecimal(request.getAmount()), request.getNumber());
        UUID uuid = UUID.randomUUID();
        String key = RED_PACKAGE_KEY + uuid;
        String[] amountsToString = new String[amounts.length];
        for (int i = 0; i < amounts.length; i++) {
            amountsToString[i] = amounts[i].toPlainString();
        }
        redisTemplate.opsForList().leftPushAll(key, amountsToString);
        redisTemplate.expire(key, 1, TimeUnit.DAYS);

        RedPackageResponse response = new RedPackageResponse();
        response.setKey(String.valueOf(uuid));
        response.setAmounts(amounts);
        return response;
    }

    @Override
    public String grab(String redPackageKey, String userId) {

        String luaScript =
                "local redPackage_key = KEYS[1] " +
                "local consumer_key = KEYS[2] " +
                "local user_id = ARGV[1] " +
                "if redis.call('hexists',consumer_key,user_id) == 1 then " +
                        "return 'already_grabbed' end " +
                "if redis.call('llen',redPackage_key) == 0 then " +
                        "return 'empty' end " +
                "local amount = redis.call('rpop',redPackage_key) " +
                "redis.call('hset',consumer_key,user_id,amount) " +
                        "return amount ";
        List<String> keys = Arrays.asList(
                RED_PACKAGE_KEY + redPackageKey,
                RED_PACKAGE_CONSUMER_KEY + redPackageKey
        );
        String result = redisTemplate.execute(new DefaultRedisScript<>(luaScript, String.class), keys, userId);
        if ("already_grabbed".equals(result)) {
            return "已经抢过了，不能再抢";
        } else if ("empty".equals(result)) {
            return "红包已经被抢光了";
        } else {
            //TODO
            // 将金额保存到数据库中，用于做统计等处理
            return "用户" + userId + "抢到" + result + "的红包";
        }
    }

    private BigDecimal[] splitRedPackage(BigDecimal totalAmount, int totalNumber) {
        // 转换为分，避免小数运算
        int totalAmountInCent = totalAmount.multiply(new BigDecimal("100")).intValue();

        if (totalAmountInCent < totalNumber) {
            throw new IllegalArgumentException("总金额不足以分发至少1分钱给每个红包");
        }
        BigDecimal[] amounts = new BigDecimal[totalNumber];
        Random random = new Random();
        int remainingAmount = totalAmountInCent;
        int remainingNumber = totalNumber;

        for (int i = 0; i < totalNumber - 1; i++) {
            int currentMax = remainingAmount / remainingNumber * 2;
            int randomAmount = random.nextInt(currentMax) + 1;
            amounts[i] = new BigDecimal(randomAmount).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

            remainingAmount -= randomAmount;
            remainingNumber--;
        }
        amounts[totalNumber - 1] = new BigDecimal(remainingAmount).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);

        return amounts;
    }
}
