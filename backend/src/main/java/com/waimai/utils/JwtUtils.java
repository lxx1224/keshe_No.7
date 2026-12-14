package com.waimai.utils;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * JWT 令牌工具类（基于 Hutool）
 */
@Component
public class JwtUtils {

    @Value("${waimai.jwt.key}")
    private String key;

    @Value("${waimai.jwt.expire-hours}")
    private long expireHours;

    /** 生成 token，载荷包含用户ID与角色 */
    public String createToken(Long userId, Integer role) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", userId);
        payload.put("role", role);
        payload.put("exp", System.currentTimeMillis() / 1000 + expireHours * 3600);
        return JWTUtil.createToken(payload, key.getBytes());
    }

    /** 校验 token 是否有效（签名 + 未过期） */
    public boolean verify(String token) {
        try {
            JWT jwt = JWTUtil.parseToken(token);
            if (!jwt.setKey(key.getBytes()).verify()) {
                return false;
            }
            Object exp = jwt.getPayload("exp");
            return exp != null && Long.parseLong(exp.toString()) > System.currentTimeMillis() / 1000;
        } catch (Exception e) {
            return false;
        }
    }

    public Long getUserId(String token) {
        Object v = JWTUtil.parseToken(token).getPayload("userId");
        return v == null ? null : Long.parseLong(v.toString());
    }

    public Integer getRole(String token) {
        Object v = JWTUtil.parseToken(token).getPayload("role");
        return v == null ? null : Integer.parseInt(v.toString());
    }
}
