package com.waimai.controller;

import com.waimai.common.Result;
import com.waimai.service.UserService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 认证接口：登录 / 注册
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @Data
    public static class LoginDTO {
        private String username;
        private String password;
    }

    @Data
    public static class RegisterDTO {
        private String username;
        private String password;
        private String nickname;
        private String phone;
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody LoginDTO dto) {
        if (dto.getUsername() == null || dto.getPassword() == null) {
            return Result.error("请输入用户名和密码");
        }
        return Result.ok(userService.login(dto.getUsername(), dto.getPassword()));
    }

    @PostMapping("/register")
    public Result<Void> register(@RequestBody RegisterDTO dto) {
        if (dto.getUsername() == null || dto.getUsername().length() < 3) {
            return Result.error("用户名至少3个字符");
        }
        if (dto.getPassword() == null || dto.getPassword().length() < 6) {
            return Result.error("密码至少6位");
        }
        userService.register(dto.getUsername(), dto.getPassword(), dto.getNickname(), dto.getPhone());
        return Result.ok();
    }
}
