package com.campusbazaar.service;

import com.campusbazaar.common.ApiException;
import com.campusbazaar.common.JsonUtil;
import com.campusbazaar.common.PasswordUtil;
import com.campusbazaar.dao.UserDao;
import com.campusbazaar.model.User;
import com.sun.net.httpserver.HttpExchange;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 用户认证与会话权限服务。
 * 使用内存 Token 会话表保存登录凭证（Authorization: Bearer <token>），适合纯 Java SE 初学者理解登录态原理。
 */
public class AuthService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_]{3,30}$");
    private static final long SESSION_TTL_HOURS = 24;

    private final UserDao userDao;
    /** 内存中的登录会话表：key = token，value = 会话记录（用户ID与过期时间）。 */
    private final Map<String, SessionRecord> sessions = new ConcurrentHashMap<>();

    public AuthService() {
        this(new UserDao());
    }

    public AuthService(UserDao userDao) {
        this.userDao = userDao;
    }

    /** 用户注册，默认分配普通用户角色（USER），成功后自动签发登录 Token。 */
    public Map<String, Object> register(Map<String, Object> body) {
        String username = trimToNull(JsonUtil.getString(body, "username"));
        String password = JsonUtil.getString(body, "password");
        String nickname = trimToNull(JsonUtil.getString(body, "nickname"));
        String studentId = trimToNull(JsonUtil.getString(body, "studentId"));
        String contact = trimToNull(JsonUtil.getString(body, "contact"));

        if (username == null || !USERNAME_PATTERN.matcher(username).matches()) {
            throw new ApiException(400, "用户名需为 3~30 位字母、数字或下划线");
        }
        if (password == null || password.length() < 6 || password.length() > 32) {
            throw new ApiException(400, "密码长度需在 6~32 位之间");
        }
        if (nickname == null || nickname.length() > 50) {
            throw new ApiException(400, "昵称不能为空且不能超过 50 个字符");
        }
        if (studentId != null && studentId.length() > 30) {
            throw new ApiException(400, "学号长度不能超过 30 个字符");
        }
        if (contact != null && contact.length() > 100) {
            throw new ApiException(400, "联系方式长度不能超过 100 个字符");
        }

        try {
            if (userDao.existsByUsername(username)) {
                throw new ApiException(409, "该用户名已被注册，请换一个");
            }

            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(PasswordUtil.sha256(password));
            user.setNickname(nickname);
            user.setStudentId(studentId);
            user.setContact(contact);
            // 安全约束：注册接口固定写入普通用户角色，不允许客户端自选管理员
            user.setRole("USER");
            user.setStatus(1);

            long newId = userDao.create(user);
            User created = userDao.findById(newId)
                    .orElseThrow(() -> new ApiException(500, "注册成功但未能读取用户信息"));
            return createSessionPayload(created);
        } catch (SQLIntegrityConstraintViolationException e) {
            throw new ApiException(409, "该用户名已被注册，请换一个", e);
        } catch (SQLException e) {
            throw new ApiException(500, "用户注册失败: " + e.getMessage(), e);
        }
    }

    /** 用户登录，校验账号密码与启用状态后签发 Token。 */
    public Map<String, Object> login(Map<String, Object> body) {
        String username = trimToNull(JsonUtil.getString(body, "username"));
        String password = JsonUtil.getString(body, "password");
        if (username == null || password == null || password.isEmpty()) {
            throw new ApiException(400, "请输入用户名和密码");
        }

        try {
            User user = userDao.findByUsername(username)
                    .orElseThrow(() -> new ApiException(401, "用户名或密码错误"));
            if (!PasswordUtil.matches(password, user.getPasswordHash())) {
                throw new ApiException(401, "用户名或密码错误");
            }
            if (user.getStatus() != 1) {
                throw new ApiException(403, "该账号已被禁用，请联系管理员");
            }
            return createSessionPayload(user);
        } catch (SQLException e) {
            throw new ApiException(500, "登录校验失败: " + e.getMessage(), e);
        }
    }

    /** 退出登录：清除当前请求携带的 Token。 */
    public void logout(HttpExchange exchange) {
        String token = extractBearerToken(exchange);
        if (token != null) {
            sessions.remove(token);
        }
    }

    /** 尝试获取当前登录用户；未登录、Token 无效或已过期时返回 Optional.empty()。 */
    public Optional<User> getCurrentUser(HttpExchange exchange) {
        String token = extractBearerToken(exchange);
        if (token == null) {
            return Optional.empty();
        }
        SessionRecord session = sessions.get(token);
        if (session == null) {
            return Optional.empty();
        }
        if (Instant.now().isAfter(session.expiresAt)) {
            sessions.remove(token);
            return Optional.empty();
        }
        try {
            Optional<User> userOpt = userDao.findById(session.userId);
            if (userOpt.isEmpty() || userOpt.get().getStatus() != 1) {
                sessions.remove(token);
                return Optional.empty();
            }
            return userOpt;
        } catch (SQLException e) {
            throw new ApiException(500, "校验登录状态失败: " + e.getMessage(), e);
        }
    }

    /** 强制要求请求必须已登录，否则抛出 401 未认证异常。 */
    public User requireLogin(HttpExchange exchange) {
        return getCurrentUser(exchange)
                .orElseThrow(() -> new ApiException(401, "请先登录后再进行此操作"));
    }

    /** 强制要求请求必须是管理员账号，否则抛出 401/403 异常。 */
    public User requireAdmin(HttpExchange exchange) {
        User user = requireLogin(exchange);
        if (!user.isAdmin()) {
            throw new ApiException(403, "仅管理员可执行此操作");
        }
        return user;
    }

    private Map<String, Object> createSessionPayload(User user) {
        String token = UUID.randomUUID().toString();
        sessions.put(token, new SessionRecord(user.getId(), Instant.now().plus(SESSION_TTL_HOURS, ChronoUnit.HOURS)));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("user", user);
        return result;
    }

    private static String extractBearerToken(HttpExchange exchange) {
        String authHeader = exchange.getRequestHeaders().getFirst("Authorization");
        if (authHeader == null || authHeader.isBlank()) {
            return null;
        }
        String trimmed = authHeader.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = trimmed.substring(7).trim();
            return token.isEmpty() ? null : token;
        }
        return null;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class SessionRecord {
        private final long userId;
        private final Instant expiresAt;

        private SessionRecord(long userId, Instant expiresAt) {
            this.userId = userId;
            this.expiresAt = expiresAt;
        }
    }
}
