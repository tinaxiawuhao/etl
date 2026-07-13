package com.nxin.framework.service.task;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ShellExecutionLockService {
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);
    private static final Duration RETRY_DELAY = Duration.ofSeconds(2);
    private static final String LOCK_PREFIX = "worker:shell-execution:";
    private static final String UNLOCK_SCRIPT = "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";

    private final StringRedisTemplate stringRedisTemplate;
    private final ScheduledExecutorService renewExecutor = Executors.newSingleThreadScheduledExecutor(new LockThreadFactory());

    public ShellExecutionLockService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    public ShellExecutionLock acquire(Long shellId) {
        if (shellId == null) {
            throw new IllegalArgumentException("shellId is required");
        }
        String key = LOCK_PREFIX + shellId;
        String token = UUID.randomUUID().toString();
        while (!Thread.currentThread().isInterrupted()) {
            Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(key, token, LOCK_TTL);
            if (Boolean.TRUE.equals(locked)) {
                ScheduledFuture<?> renewal = renewExecutor.scheduleAtFixedRate(
                        () -> renew(key, token),
                        LOCK_TTL.toMillis() / 3,
                        LOCK_TTL.toMillis() / 3,
                        TimeUnit.MILLISECONDS);
                return new ShellExecutionLock(key, token, renewal);
            }
            sleepBeforeRetry();
        }
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Interrupted while acquiring shell execution lock for shell " + shellId);
    }

    private void renew(String key, String token) {
        try {
            String existing = stringRedisTemplate.opsForValue().get(key);
            if (token.equals(existing)) {
                stringRedisTemplate.expire(key, LOCK_TTL);
            }
        } catch (Exception e) {
            log.error("Failed to renew shell execution lock {}", key, e);
        }
    }

    private void sleepBeforeRetry() {
        try {
            Thread.sleep(RETRY_DELAY.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public final class ShellExecutionLock implements AutoCloseable {
        private final String key;
        private final String token;
        private final ScheduledFuture<?> renewal;

        private ShellExecutionLock(String key, String token, ScheduledFuture<?> renewal) {
            this.key = key;
            this.token = token;
            this.renewal = renewal;
        }

        @Override
        public void close() {
            renewal.cancel(false);
            stringRedisTemplate.execute(new DefaultRedisScript<>(UNLOCK_SCRIPT, Long.class), Collections.singletonList(key), token);
        }
    }

    private static final class LockThreadFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable);
            thread.setName("shell-execution-lock-renew");
            thread.setDaemon(true);
            return thread;
        }
    }
}
