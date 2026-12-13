package com.campusbazaar.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 密码哈希工具类（使用 Java 标准库自带的 SHA-256）。
 * 与 database/schema.sql 中的初始测试账号密码哈希算法保持一致。
 */
public final class PasswordUtil {
    private PasswordUtil() { }

    /** 将明文密码计算为 64 位小写十六进制 SHA-256 哈希字符串。 */
    public static String sha256(String rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("密码不能为空");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("当前 JDK 不支持 SHA-256", e);
        }
    }

    /** 校验明文密码与数据库中的密码哈希是否匹配。 */
    public static boolean matches(String rawPassword, String storedHash) {
        if (rawPassword == null || storedHash == null) {
            return false;
        }
        byte[] actual = sha256(rawPassword).getBytes(StandardCharsets.UTF_8);
        byte[] expected = storedHash.trim().toLowerCase().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(actual, expected);
    }
}
