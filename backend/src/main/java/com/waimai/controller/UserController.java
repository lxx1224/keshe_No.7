package com.waimai.controller;

import com.waimai.common.Result;
import com.waimai.entity.User;
import com.waimai.mapper.UserMapper;
import com.waimai.service.UserService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;

/**
 * 用户接口：个人资料、修改密码
 * 说明：管理员的用户管理接口统一放在 AdminController（/api/admin/users），
 * 由 JwtInterceptor 按路径前缀统一做角色鉴权，避免普通用户越权读取全平台账号。
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;

    @GetMapping("/info")
    public Result<User> info(HttpServletRequest request) {
        User user = userMapper.selectById((Long) request.getAttribute("userId"));
        if (user == null) {
            return Result.error("用户不存在");
        }
        user.setPassword(null);
        return Result.ok(user);
    }

    @Data
    public static class ProfileDTO {
        private String nickname;
        private String phone;
        private String email;
        private String avatar;
    }

    @PutMapping("/info")
    public Result<Void> update(@RequestBody ProfileDTO dto, HttpServletRequest request) {
        userService.updateProfile((Long) request.getAttribute("userId"),
                dto.getNickname(), dto.getPhone(), dto.getEmail(), dto.getAvatar());
        return Result.ok();
    }

    @Data
    public static class PasswordDTO {
        private String oldPassword;
        private String newPassword;
    }

    @PutMapping("/password")
    public Result<Void> password(@RequestBody PasswordDTO dto, HttpServletRequest request) {
        if (dto.getNewPassword() == null || dto.getNewPassword().length() < 6) {
            return Result.error("新密码至少6位");
        }
        userService.changePassword((Long) request.getAttribute("userId"), dto.getOldPassword(), dto.getNewPassword());
        return Result.ok();
    }
}
