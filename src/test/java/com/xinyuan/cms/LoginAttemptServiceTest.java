package com.xinyuan.cms;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.service.LoginAttemptService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 登录失败限流测试。
 */
class LoginAttemptServiceTest {

    @Test
    void accountShouldBeBlockedAfterConfiguredFailures() {
        LoginAttemptService service = new LoginAttemptService(2, 60, 10, 60, 30);

        service.checkAllowed("alice", "10.0.0.1");
        service.onFailure("alice", "10.0.0.1");
        service.checkAllowed("alice", "10.0.0.1");
        service.onFailure("alice", "10.0.0.1");

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.checkAllowed("alice", "10.0.0.1"));
        assertEquals(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS.getCode(), ex.getCode());
    }

    @Test
    void ipShouldBeBlockedAfterFailuresAcrossDifferentAccounts() {
        LoginAttemptService service = new LoginAttemptService(5, 60, 2, 60, 30);

        service.onFailure("alice", "10.0.0.2");
        service.onFailure("bob", "10.0.0.2");

        assertThrows(BusinessException.class, () -> service.checkAllowed("charlie", "10.0.0.2"));
    }

    @Test
    void successfulLoginShouldClearAccountFailureCounter() {
        LoginAttemptService service = new LoginAttemptService(2, 60, 10, 60, 30);

        service.onFailure("alice", "10.0.0.3");
        service.onSuccess("alice");
        service.onFailure("alice", "10.0.0.3");

        // 清除后只积累了一次失败，不应触发阈值
        service.checkAllowed("alice", "10.0.0.3");
    }
}
