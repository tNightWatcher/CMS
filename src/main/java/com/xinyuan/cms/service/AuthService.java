package com.xinyuan.cms.service;

import com.xinyuan.cms.common.BusinessException;
import com.xinyuan.cms.common.ErrorCode;
import com.xinyuan.cms.dto.LoginDTO;
import com.xinyuan.cms.dto.RegisterDTO;
import com.xinyuan.cms.entity.Company;
import com.xinyuan.cms.entity.CompanyMember;
import com.xinyuan.cms.entity.User;
import com.xinyuan.cms.mapper.CompanyMapper;
import com.xinyuan.cms.mapper.CompanyMemberMapper;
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

    public static final String AVATAR_TYPE_DEFAULT = "default";
    public static final String AVATAR_TYPE_UPLOAD = "upload";
    public static final int DEFAULT_AVATAR_COUNT = 100;

    /** 会话令牌有效期（毫秒），默认 12 小时；可通过 app.auth.token-ttl-millis 配置 */
    private final long tokenTtlMillis;

    private final UserMapper userMapper;
    private final CompanyMapper companyMapper;
    private final CompanyMemberMapper companyMemberMapper;
    private final LoginAttemptService loginAttemptService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();
    /** token -> 会话信息（内存存储，单机有效；重启后需重新登录） */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public AuthService(UserMapper userMapper,
                       CompanyMapper companyMapper,
                       CompanyMemberMapper companyMemberMapper,
                       LoginAttemptService loginAttemptService,
                       @Value("${app.auth.token-ttl-millis:43200000}") long tokenTtlMillis) {
        this.userMapper = userMapper;
        this.companyMapper = companyMapper;
        this.companyMemberMapper = companyMemberMapper;
        this.loginAttemptService = loginAttemptService;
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
        if (userMapper.selectByPhone(username) != null) {
            log.warn("注册失败：账号与已有手机号冲突, username={}", username);
            throw new BusinessException(ErrorCode.USERNAME_DUPLICATE, "账号已存在");
        }

        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(password));
        String nickname = dto.getNickname() == null ? null : dto.getNickname().trim();
        user.setNickname(nickname == null || nickname.isEmpty() ? null : nickname);
        user.setPhone(null);
        user.setAvatarType(AVATAR_TYPE_DEFAULT);
        user.setAvatarKey(randomDefaultAvatarKey());
        user.setAvatarStorageType(null);
        user.setStatus(1);
        userMapper.insert(user);

        Company company = new Company();
        company.setName(username + "的公司");
        company.setCreatedByUserId(user.getId());
        company.setDefaultCompany(true);
        company.setStatus(CompanyService.STATUS_ACTIVE);
        companyMapper.insert(company);

        CompanyMember admin = new CompanyMember();
        admin.setCompanyId(company.getId());
        admin.setUserId(user.getId());
        admin.setRole(CompanyService.ROLE_ADMIN);
        companyMemberMapper.insert(admin);
        userMapper.updateRegistrationCompany(user.getId(), company.getId(), company.getId());
        user.setDefaultCompanyId(company.getId());
        user.setCurrentCompanyId(company.getId());
        log.info("用户注册成功并创建默认公司, userId={}, companyId={}", user.getId(), company.getId());
        return toVO(user);
    }

    /**
     * 登录：校验密码，账号可以是用户名或手机号；成功后生成会话令牌。
     *
     * @return 登录结果（令牌 + 用户信息）
     */
    @Transactional
    public LoginResult login(LoginDTO dto) {
        return doLogin(dto, null);
    }

    /**
     * 登录入口：供 Web 层传入客户端地址，用于登录失败限流。
     */
    @Transactional
    public LoginResult login(LoginDTO dto, String clientIp) {
        return doLogin(dto, clientIp);
    }

    private LoginResult doLogin(LoginDTO dto, String clientIp) {
        String username = dto.getUsername() == null ? null : dto.getUsername().trim();
        String password = dto.getPassword();
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            log.warn("登录失败：账号或密码为空");
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "账号或密码错误");
        }
        loginAttemptService.checkAllowed(username, clientIp);
        User user = userMapper.selectByUsername(username);
        if (user == null) {
            user = userMapper.selectByPhone(username);
        }
        boolean alternateIdentifier = user != null && !user.getUsername().equalsIgnoreCase(username);
        if (alternateIdentifier) {
            loginAttemptService.checkAllowed(user.getUsername(), null);
        }
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            loginAttemptService.onFailure(username, clientIp);
            if (alternateIdentifier) {
                loginAttemptService.onFailure(user.getUsername(), null);
            }
            log.warn("登录失败：账号或密码错误");
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "账号或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            loginAttemptService.onFailure(username, clientIp);
            if (alternateIdentifier) {
                loginAttemptService.onFailure(user.getUsername(), null);
            }
            log.warn("登录失败：账号已被禁用, userId={}", user.getId());
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS, "账号已被禁用");
        }
        loginAttemptService.onSuccess(username);
        if (alternateIdentifier) {
            loginAttemptService.onSuccess(user.getUsername());
        }
        ensureDefaultAvatar(user);
        userMapper.updateLastLoginTime(user.getId());
        user.setLastLoginTime(LocalDateTime.now());

        String token = generateToken();
        String csrfToken = generateToken();
        sessions.put(token, new Session(user.getId(), System.currentTimeMillis() + tokenTtlMillis, csrfToken));
        log.info("用户登录成功, userId={}, username={}", user.getId(), user.getUsername());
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
        ensureDefaultAvatar(user);
        return toVO(user);
    }

    /**
     * 获取当前登录会话的 CSRF 令牌；会话不存在或已过期时返回 null。
     */
    public String csrfToken(String token) {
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
        return session.csrfToken;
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

    /**
     * 修改密码后失效该用户的其它会话，保留当前会话。
     */
    public void logoutOtherSessions(Long userId, String keepToken) {
        if (userId == null) {
            return;
        }
        sessions.entrySet().removeIf(entry ->
                userId.equals(entry.getValue().userId) && !entry.getKey().equals(keepToken));
    }

    /**
     * 老用户没有头像信息时随机分配一个内置默认头像。
     */
    public void ensureDefaultAvatar(User user) {
        if (user == null) {
            return;
        }
        boolean uploaded = AVATAR_TYPE_UPLOAD.equals(user.getAvatarType())
                && user.getAvatarKey() != null && !user.getAvatarKey().isBlank();
        if (uploaded) {
            return;
        }
        boolean validDefault = AVATAR_TYPE_DEFAULT.equals(user.getAvatarType())
                && isValidDefaultAvatarKey(user.getAvatarKey());
        if (validDefault) {
            return;
        }
        user.setAvatarType(AVATAR_TYPE_DEFAULT);
        user.setAvatarKey(randomDefaultAvatarKey());
        user.setAvatarStorageType(null);
        if (user.getId() != null) {
            userMapper.updateAvatar(user.getId(), user.getAvatarType(), user.getAvatarKey(), null);
        }
    }

    public UserVO toVO(User user) {
        return UserVO.from(user);
    }

    private String randomDefaultAvatarKey() {
        return String.format("%03d", secureRandom.nextInt(DEFAULT_AVATAR_COUNT) + 1);
    }

    private boolean isValidDefaultAvatarKey(String key) {
        if (key == null || !key.matches("\\d{3}")) {
            return false;
        }
        int index = Integer.parseInt(key);
        return index >= 1 && index <= DEFAULT_AVATAR_COUNT;
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static final class Session {
        private final Long userId;
        private final long expiresAt;
        private final String csrfToken;

        private Session(Long userId, long expiresAt, String csrfToken) {
            this.userId = userId;
            this.expiresAt = expiresAt;
            this.csrfToken = csrfToken;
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
