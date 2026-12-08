package com.wms.warehouse.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class OrderKeyService {

    private static final Logger log = LoggerFactory.getLogger(OrderKeyService.class);
    private static final RedisScript<Long> RELEASE_IF_OWNED = RedisScript.of("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public OrderKeyService(StringRedisTemplate redis, @Value("${warehouse.order-key.ttl}") Duration ttl) {
        this.redis = redis;
        this.ttl = ttl;
    }

    public String claim(String username, String key) {
        if (key.isBlank() || key.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must contain between 1 and 128 characters");
        }

        String token = UUID.randomUUID().toString();
        Boolean claimed;
        try {
            claimed = redis.opsForValue().setIfAbsent(redisKey(username, key), token, ttl);
        } catch (DataAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Order request keys are temporarily unavailable", exception);
        }

        if (!Boolean.TRUE.equals(claimed)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order already sent");
        }
        return token;
    }

    public void release(String username, String key, String token) {
        try {
            redis.execute(RELEASE_IF_OWNED, List.of(redisKey(username, key)), token);
        } catch (DataAccessException exception) {
            log.warn("Could not release a rejected order request key; it will expire");
        }
    }

    private String redisKey(String username, String key) {
        return "warehouse:order:" + username + ":" + key;
    }
}
