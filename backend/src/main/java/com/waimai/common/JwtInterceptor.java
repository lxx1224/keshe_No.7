package com.waimai.common;

import com.waimai.entity.User;
import com.waimai.mapper.UserMapper;
import com.waimai.utils.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 登录拦截器：校验 JWT，并把用户ID、角色放入请求属性；
 * 同时按路径做角色鉴权：/api/merchant/** 需商家(1)，/api/admin/** 需管理员(2)
 */
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return reject(response, 401, "请先登录");
        }
        String token = auth.substring(7);
        if (!jwtUtils.verify(token)) {
            return reject(response, 401, "登录已过期，请重新登录");
        }
        Long userId = jwtUtils.getUserId(token);
        Integer role = jwtUtils.getRole(token);
        if (userId == null) {
            return reject(response, 401, "登录已过期，请重新登录");
        }
        // 回查账号状态：被管理员禁用的账号，其旧令牌立即失效（而不是等到令牌过期）
        User user = userMapper.selectById(userId);
        if (user == null || (user.getStatus() != null && user.getStatus() == 0)) {
            return reject(response, 401, "账号已被禁用，请联系管理员");
        }
        request.setAttribute("userId", userId);
        request.setAttribute("role", role);

        // 角色鉴权
        String uri = request.getRequestURI();
        if (uri.startsWith("/api/admin") && (role == null || role != 2)) {
            return reject(response, 403, "需要管理员权限");
        }
        if (uri.startsWith("/api/merchant") && (role == null || role != 1)) {
            return reject(response, 403, "需要商家权限");
        }
        return true;
    }

    /** 统一输出 JSON 错误体，字段与 Result 保持一致 */
    private boolean reject(HttpServletResponse response, int code, String msg) throws Exception {
        response.setStatus(code);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + code + ",\"msg\":\"" + msg + "\",\"data\":null}");
        return false;
    }
}
