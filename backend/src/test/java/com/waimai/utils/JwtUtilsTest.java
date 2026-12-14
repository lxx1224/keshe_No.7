package com.waimai.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 工具单元测试：令牌生成、验签、载荷提取与过期/篡改拦截
 */
class JwtUtilsTest {

    private JwtUtils jwtUtils;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "key", "unit-test-secret-key-group7");
        ReflectionTestUtils.setField(jwtUtils, "expireHours", 72L);
    }

    @Test
    void createVerifyAndExtractClaims() {
        String token = jwtUtils.createToken(6L, 0);
        assertNotNull(token);
        assertTrue(jwtUtils.verify(token));
        assertEquals(6L, jwtUtils.getUserId(token));
        assertEquals(0, jwtUtils.getRole(token));
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwtUtils.createToken(1L, 2);
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertFalse(jwtUtils.verify(tampered));
        assertFalse(jwtUtils.verify("invalid.jwt.token"));
    }

    @Test
    void expiredTokenIsRejected() {
        ReflectionTestUtils.setField(jwtUtils, "expireHours", -1L);
        String expired = jwtUtils.createToken(2L, 1);
        assertFalse(jwtUtils.verify(expired));
    }
}
