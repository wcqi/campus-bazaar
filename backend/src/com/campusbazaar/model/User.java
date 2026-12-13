package com.campusbazaar.model;

import com.campusbazaar.common.Jsonable;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 用户实体，对应数据库中的 users 表。
 * 注意：序列化为 JSON 时刻意不包含 passwordHash，防止密码摘要泄露给前端。
 */
public class User implements Jsonable {
    private long id;
    private String username;
    private String passwordHash;
    private String nickname;
    private String studentId;
    private String contact;
    private String role = "USER";
    private int status = 1;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }
    public String getContact() { return contact; }
    public void setContact(String contact) { this.contact = contact; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public int getStatus() { return status; }
    public void setStatus(int status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role);
    }

    @Override
    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("username", username);
        map.put("nickname", nickname);
        map.put("studentId", studentId);
        map.put("contact", contact);
        map.put("role", role);
        map.put("status", status);
        map.put("createdAt", createdAt);
        return map;
    }
}
