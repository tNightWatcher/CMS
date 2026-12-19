package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.LoginDTO;
import com.xinyuan.cms.dto.RegisterDTO;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.mapper.UserMapper;
import com.xinyuan.cms.vo.UserVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 认证服务：账号密码注册 / 登录 / 会话令牌管理。
 * <p>鉴权方式可替换：当前使用内存会话令牌（前端通过 Authorization: Bearer 或 Cookie 携带），
 * 后续如需改为 JWT 或 Redis 存储，只需替换本类的令牌存取部分，接口契约不变。</p>
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    /** 会话令牌有效期（毫秒），默认 12 小时；可通过 app.auth.token-ttl-millis 配置 */
    private final long tokenTtlMillis;

    private final UserMapper userMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();
    /** token -> 会话信息（内存存储，单机有效；重启后需重新登录） */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public AuthService(UserMapper userMapper,
                       @Value("${app.auth.token-ttl-millis:43200000}") long tokenTtlMillis) {
        this.userMapper = userMapper;
        this.tokenTtlMillis = tokenTtlMillis;
    }

    /**
     * 注册：账号唯一，密码 BCrypt 哈希后入库。
     */
    @Transactional
    public UserVO register(RegisterDTO dto) {
        String username = dto.getUsername() == null ? null : dto.getUsername().trim();
        if (username == null || username.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "账号不能为空");
        }
        String password = dto.getPassword();
        if (password == null || password.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "密码不能为空");
        }
        if (password.length() < 6 || password.length() > 64) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "密码长度需为 6~64 位");
        }
        if (userMapper.countByUsername(username) > 0) {
            log.warn("注册失败：账号已存在, username={}", username);
            throw new BusinessException(ErrorCode.USERNAME_DUPLICATE, "账号已存在");
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        String nickname = dto.getNickname() == null ? null : dto.getNickname().trim();
        user.setNickname(nickname == null || nickname.isEmpty() ? null : nickname);
        user.setStatus(1);
        userMapper.insert(user);
        log.info("用户注册成功, userId={}, username={}", user.getId(), username);
        return toVO(user);
    }

    /**
     * 登录：校验账号密码，成功后生成会话令牌。
     *
     * @return 登录结果（令牌 + 用户信息）
     */
    @Transactional
    public LoginResult login(LoginDTO dto) {
        String username = dto.getUsername() == null ? null : dto.getUsername().trim();
        String password = dto.getPassword();
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.warn("登录失败：账号或密码为空");
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "账号或密码错误");
        }
        User user = userMapper.selectByUsername(username);
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            log.warn("登录失败：账号不存在或密码错误, username={}", username);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "账号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            log.warn("登录失败：账号已被禁用, username={}", username);
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "账号已被禁用");
        }
        userMapper.updateLastLoginTime(user.getId());
        user.setLastLoginTime(LocalDateTime.now());

        String token = generateToken();
        sessions.put(token, new Session(user.getId(), System.currentTimeMillis() + tokenTtlMillis));
        log.info("用户登录成功, userId={}, username={}", user.getId(), username);
        return new LoginResult(token, toVO(user));
    }

    /**
     * 根据令牌解析当前用户；令牌无效或过期返回 null。
     */
    public UserVO currentUser(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Session session = sessions.get(token);
        if (session == null) {
            return null;
        }
        if (session.expiresAt < System.currentTimeMillis()) {
            sessions.remove(token);
            return null;
        }
        User user = userMapper.selectById(session.userId);
        if (user == null || (user.getStatus() != null && user.getStatus() == 0)) {
            sessions.remove(token);
            return null;
        }
        return toVO(user);
    }

    /**
     * 退出登录：移除令牌。
     */
    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
        log.info("用户退出登录");
    }

    public UserVO toVO(User user) {
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        return vo;
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static final class Session {
        private final Long userId;
        private final long expiresAt;

        private Session(Long userId, long expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }
    }

    /**
     * 登录结果：令牌 + 用户信息。
     */
    public static class LoginResult {
        private final String token;
        private final UserVO user;

        public LoginResult(String token, UserVO user) {
            this.token = token;
            this.user = user;
        }

        public String getToken() {
            return token;
        }

        public UserVO getUser() {
            return user;
        }
    }
}
