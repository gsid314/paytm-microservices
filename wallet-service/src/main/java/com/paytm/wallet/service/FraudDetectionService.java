package com.paytm.wallet.service;

import com.paytm.common.exception.FraudDetectedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;

@Service @RequiredArgsConstructor @Slf4j
public class FraudDetectionService {

    private final RedisTemplate<String, String> redis;

    private static final int        MAX_DAILY_COUNT  = 20;
    private static final BigDecimal MAX_DAILY_AMOUNT = new BigDecimal("100000");
    private static final int        MAX_VELOCITY     = 5;

    public void checkTransfer(String userId, BigDecimal amount) {
        String today = LocalDate.now().toString();

        // Rule 1: max 20 transfers per day
        String countKey = "fraud:count:" + userId + ":" + today;
        String countStr = redis.opsForValue().get(countKey);
        int count = countStr != null ? Integer.parseInt(countStr) : 0;
        if (count >= MAX_DAILY_COUNT)
            throw new FraudDetectedException("Daily transfer limit of " + MAX_DAILY_COUNT + " reached");

        // Rule 2: max ₹1,00,000 per day
        String amountKey = "fraud:amount:" + userId + ":" + today;
        String amountStr = redis.opsForValue().get(amountKey);
        BigDecimal totalToday = amountStr != null ? new BigDecimal(amountStr) : BigDecimal.ZERO;
        if (totalToday.add(amount).compareTo(MAX_DAILY_AMOUNT) > 0)
            throw new FraudDetectedException("Daily transfer amount limit of ₹" + MAX_DAILY_AMOUNT + " reached");

        // Rule 3: max 5 transfers in 60 seconds (velocity check)
        String velocityKey = "fraud:velocity:" + userId;
        Long recentCount = redis.opsForZSet().count(velocityKey,
                System.currentTimeMillis() - 60_000, System.currentTimeMillis());
        if (recentCount != null && recentCount >= MAX_VELOCITY)
            throw new FraudDetectedException("Too many transfers in a short time. Please wait.");

        // All checks passed — increment counters
        redis.opsForValue().increment(countKey);
        redis.expire(countKey, Duration.ofDays(1));

        redis.opsForValue().set(amountKey, totalToday.add(amount).toPlainString(), Duration.ofDays(1));

        redis.opsForZSet().add(velocityKey,
                String.valueOf(System.currentTimeMillis()), System.currentTimeMillis());
        redis.expire(velocityKey, Duration.ofMinutes(2));
    }
}
