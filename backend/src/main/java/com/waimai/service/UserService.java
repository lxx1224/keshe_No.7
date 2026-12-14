package com.waimai.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.waimai.common.BusinessException;
import com.waimai.entity.User;
import com.waimai.mapper.UserMapper;
import com.waimai.utils.PasswordUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户/认证业务
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final com.waimai.utils.JwtUtils jwtUtils;

    /** 登录：校验用户名密码与账号状态，签发 JWT */
    public Map<String, Object> login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new BusinessException("用户名和密码不能为空");
        }
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (user == null || !PasswordUtils.matches(password, user.getPassword())) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BusinessException("账号已被禁用，请联系管理员");
        }
        // 旧 SHA-256 摘要登录成功后自动升级为 BCrypt，用户无感知
        if (PasswordUtils.isLegacy(user.getPassword())) {
            userMapper.update(null, new LambdaUpdateWrapper<User>()
                    .eq(User::getId, user.getId())
                    .set(User::getPassword, PasswordUtils.encode(password)));
        }
        String token = jwtUtils.createToken(user.getId(), user.getRole());
        user.setPassword(null);
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("user", user);
        return result;
    }

    /** 注册（仅顾客角色） */
    public void register(String username, String password, String nickname, String phone) {
        if (username == null || username.isBlank()) {
            throw new BusinessException("用户名不能为空");
        }
        if (username.length() < 3 || username.length() > 20) {
            throw new BusinessException("用户名长度需为3~20位");
        }
        if (password == null || password.length() < 6) {
            throw new BusinessException("密码至少6位");
        }
        if (phone != null && !phone.isBlank() && !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确（11位手机号）");
        }
        if (nickname != null && nickname.length() > 50) {
            throw new BusinessException("昵称不能超过50个字符");
        }
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, username));
        if (count > 0) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(PasswordUtils.encode(password));
        user.setNickname(nickname == null || nickname.isBlank() ? username : nickname);
        user.setPhone(phone != null && phone.isBlank() ? null : phone);
        user.setRole(0);
        user.setStatus(1);
        user.setBalance(new java.math.BigDecimal("0"));
        userMapper.insert(user);
    }

    /** 修改个人资料 */
    public void updateProfile(Long userId, String nickname, String phone, String email, String avatar) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        if (nickname != null && !nickname.isBlank()) {
            if (nickname.length() > 50) throw new BusinessException("昵称不能超过50个字符");
            user.setNickname(nickname);
        }
        if (phone != null && !phone.isBlank()) {
            if (!phone.matches("^1[3-9]\\d{9}$")) throw new BusinessException("手机号格式不正确（11位手机号）");
            user.setPhone(phone);
        }
        if (email != null) {
            if (!email.isBlank() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new BusinessException("邮箱格式不正确");
            }
            user.setEmail(email);
        }
        if (avatar != null) user.setAvatar(avatar);
        userMapper.updateById(user);
    }

    /** 修改密码 */
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        if (oldPassword == null || newPassword == null) {
            throw new BusinessException("请填写原密码与新密码");
        }
        if (newPassword.length() < 6) {
            throw new BusinessException("新密码至少6位");
        }
        User user = userMapper.selectById(userId);
        if (user == null || !PasswordUtils.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("原密码错误");
        }
        user.setPassword(PasswordUtils.encode(newPassword));
        userMapper.updateById(user);
    }
}
