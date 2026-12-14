package com.waimai.utils;

import cn.hutool.crypto.digest.DigestUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 密码工具单元测试：BCrypt 随机盐、校验以及历史 SHA-256 兼容识别
 */
class PasswordUtilsTest {

    @Test
    void encodeProducesSaltedBcryptHashAndMatches() {
        String h1 = PasswordUtils.encode("user01pass");
        String h2 = PasswordUtils.encode("user01pass");

        assertNotNull(h1);
        assertTrue(h1.startsWith("$2"));
        assertNotEquals(h1, h2, "BCrypt 每次加密应生成不同随机盐");
        assertTrue(PasswordUtils.matches("user01pass", h1));
        assertFalse(PasswordUtils.matches("wrongpass", h1));
        assertFalse(PasswordUtils.isLegacy(h1));
    }

    @Test
    void matchesLegacySha256AndDetectsLegacyFormat() {
        String sha = DigestUtil.sha256Hex("123456");
        assertTrue(PasswordUtils.isLegacy(sha));
        assertTrue(PasswordUtils.matches("123456", sha));
        assertFalse(PasswordUtils.matches("1234567", sha));
    }

    @Test
    void handlesNullAndMalformedStoredHashSafely() {
        assertFalse(PasswordUtils.matches(null, "$2a$10$abcdef"));
        assertFalse(PasswordUtils.matches("123456", null));
        assertFalse(PasswordUtils.matches("123456", "$2a$invalid-bcrypt-hash"));
        assertFalse(PasswordUtils.isLegacy(null));
        assertFalse(PasswordUtils.isLegacy("not-a-sha256-hex"));
    }
}
