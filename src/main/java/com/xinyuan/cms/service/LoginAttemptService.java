package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败限流：按登录账号和客户端 IP 分别统计滑动时间窗口内的失败次数。
 */
@Service
public class LoginAttemptService {

    private final int maxAccountFailures;
    private final long accountWindowMillis;
    private final int maxIpFailures;
    private final long ipWindowMillis;
    private final long blockMillis;
    private final ConcurrentHashMap<String, AttemptState> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService(
            @Value("${app.auth.login.max-account-failures:5}") int maxAccountFailures,
            @Value("${app.auth.login.account-window-seconds:600}") long accountWindowSeconds,
            @Value("${app.auth.login.max-ip-failures:20}") int maxIpFailures,
            @Value("${app.auth.login.ip-window-seconds:600}") long ipWindowSeconds,
            @Value("${app.auth.login.block-seconds:900}") long blockSeconds) {
        this.maxAccountFailures = Math.max(1, maxAccountFailures);
        this.accountWindowMillis = Math.max(1, accountWindowSeconds) * 1000L;
        this.maxIpFailures = Math.max(1, maxIpFailures);
        this.ipWindowMillis = Math.max(1, ipWindowSeconds) * 1000L;
        this.blockMillis = Math.max(1, blockSeconds) * 1000L;
    }

    public void checkAllowed(String account, String clientIp) {
        long now = System.currentTimeMillis();
        checkKey(accountKey(account), now);
        checkKey(ipKey(clientIp), now);
    }

    public void onFailure(String account, String clientIp) {
        long now = System.currentTimeMillis();
        recordFailure(accountKey(account), maxAccountFailures, accountWindowMillis, now);
        recordFailure(ipKey(clientIp), maxIpFailures, ipWindowMillis, now);
    }

    public void onSuccess(String account) {
        String key = accountKey(account);
        if (key != null) {
            attempts.remove(key);
        }
    }

    private void checkKey(String key, long now) {
        if (key == null) {
            return;
        }
        AttemptState state = attempts.get(key);
        if (state == null) {
            return;
        }
        synchronized (state) {
            if (state.blockedUntil > now) {
                throw new BusinessException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS);
            }
            if (state.blockedUntil > 0) {
                state.blockedUntil = 0;
                state.events.clear();
            }
            prune(state, now);
        }
    }

    private void recordFailure(String key, int maxFailures, long windowMillis, long now) {
        if (key == null) {
            return;
        }
        AttemptState state = attempts.computeIfAbsent(key,
                ignored -> new AttemptState(maxFailures, windowMillis));
        synchronized (state) {
            if (state.blockedUntil > now) {
                return;
            }
            if (state.blockedUntil > 0) {
                state.blockedUntil = 0;
                state.events.clear();
            }
            prune(state, now);
            state.events.addLast(now);
            if (state.events.size() >= state.maxFailures) {
                state.blockedUntil = now + blockMillis;
                state.events.clear();
            }
        }
    }

    private void prune(AttemptState state, long now) {
        while (!state.events.isEmpty() && state.events.peekFirst() < now - state.windowMillis) {
            state.events.removeFirst();
        }
    }

    /**
     * 定期清理长时间没有新失败记录的账号/IP 状态，避免匿名探测请求让内存持续增长。
     */
    @Scheduled(fixedDelayString = "${app.auth.login.cleanup-interval-millis:600000}")
    public void cleanupExpired() {
        long now = System.currentTimeMillis();
        attempts.entrySet().removeIf(entry -> {
            AttemptState state = entry.getValue();
            synchronized (state) {
                if (state.blockedUntil > now) {
                    return false;
                }
                prune(state, now);
                return state.events.isEmpty();
            }
        });
    }

    private String accountKey(String account) {
        if (account == null || account.isBlank()) {
            return null;
        }
        return "account:" + account.trim().toLowerCase(Locale.ROOT);
    }

    private String ipKey(String clientIp) {
        if (clientIp == null || clientIp.isBlank()) {
            return null;
        }
        return "ip:" + clientIp.trim();
    }

    private static final class AttemptState {
        private final int maxFailures;
        private final long windowMillis;
        private final Deque<Long> events = new ArrayDeque<>();
        private long blockedUntil;

        private AttemptState(int maxFailures, long windowMillis) {
            this.maxFailures = maxFailures;
            this.windowMillis = windowMillis;
        }
    }
}
