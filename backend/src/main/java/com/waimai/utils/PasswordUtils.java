package com.waimai.utils;

import cn.hutool.crypto.digest.BCrypt;
import cn.hutool.crypto.digest.DigestUtil;

/**
 * 密码工具：新密码使用 BCrypt；兼容历史 SHA-256 摘要，登录成功后由 UserService 自动升级。
 */
public final class PasswordUtils {

    private PasswordUtils() {
    }

    public static String encode(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    public static boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null) {
            return false;
        }
        if (storedPassword.startsWith("$2")) {
            try {
                return BCrypt.checkpw(rawPassword, storedPassword);
            } catch (IllegalArgumentException e) {
                return false;
            }
        }
        // 兼容旧数据：64 位十六进制 SHA-256 摘要
        return DigestUtil.sha256Hex(rawPassword).equalsIgnoreCase(storedPassword);
    }

    /** 判断是否为旧版 SHA-256 摘要，用于登录后渐进升级 */
    public static boolean isLegacy(String storedPassword) {
        return storedPassword != null && storedPassword.matches("(?i)^[0-9a-f]{64}$");
    }
}
