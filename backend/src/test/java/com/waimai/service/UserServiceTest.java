package com.waimai.service;

import cn.hutool.crypto.digest.DigestUtil;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.waimai.common.BusinessException;
import com.waimai.entity.User;
import com.waimai.mapper.UserMapper;
import com.waimai.utils.JwtUtils;
import com.waimai.utils.PasswordUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * UserService 单元测试：注册校验、BCrypt 加密与旧 SHA-256 迁移、禁用拦截、资料与改密校验
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @BeforeAll
    static void initTableInfo() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), User.class);
    }

    @Mock
    private UserMapper userMapper;

    @Mock
    private JwtUtils jwtUtils;

    @InjectMocks
    private UserService userService;

    @Test
    void registerSuccessEncodesPasswordWithBcrypt() {
        when(userMapper.selectCount(any())).thenReturn(0L);

        userService.register("newuser", "secret123", "测试同学", "13912345678");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userMapper).insert(captor.capture());
        User saved = captor.getValue();
        assertEquals("newuser", saved.getUsername());
        assertTrue(saved.getPassword().startsWith("$2"));
        assertTrue(PasswordUtils.matches("secret123", saved.getPassword()));
        assertEquals(0, saved.getRole());
        assertEquals(1, saved.getStatus());
        assertEquals(BigDecimal.ZERO, saved.getBalance());
    }

    @Test
    void registerRejectsInvalidInputsAndDuplicateUsername() {
        assertThrows(BusinessException.class, () -> userService.register("ab", "123456", "短名", null));
        assertThrows(BusinessException.class, () -> userService.register("validuser", "12345", "短密", null));
        assertThrows(BusinessException.class, () -> userService.register("validuser", "123456", "错手机", "12345"));

        when(userMapper.selectCount(any())).thenReturn(1L);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> userService.register("user01", "123456", "重名", "13900000001"));
        assertEquals("用户名已存在", ex.getMessage());
        verify(userMapper, never()).insert(any());
    }

    @Test
    void loginUpgradesLegacySha256ToBcryptAndHidesPassword() {
        User legacy = new User();
        legacy.setId(6L);
        legacy.setUsername("user01");
        legacy.setPassword(DigestUtil.sha256Hex("123456"));
        legacy.setRole(0);
        legacy.setStatus(1);

        when(userMapper.selectOne(any())).thenReturn(legacy);
        when(jwtUtils.createToken(6L, 0)).thenReturn("mock-jwt-token");

        Map<String, Object> res = userService.login("user01", "123456");

        assertEquals("mock-jwt-token", res.get("token"));
        assertNull(((User) res.get("user")).getPassword(), "响应中严禁泄露密码哈希");
        verify(userMapper).update(isNull(), any());
    }

    @Test
    void loginRejectsWrongPasswordAndDisabledAccount() {
        User active = new User();
        active.setId(7L);
        active.setUsername("user1");
        active.setPassword(PasswordUtils.encode("123456"));
        active.setStatus(1);
        when(userMapper.selectOne(any())).thenReturn(active);

        assertThrows(BusinessException.class, () -> userService.login("user1", "wrong"));

        active.setStatus(0);
        BusinessException disabledEx = assertThrows(BusinessException.class, () -> userService.login("user1", "123456"));
        assertTrue(disabledEx.getMessage().contains("禁用"));
    }

    @Test
    void updateProfileAndChangePasswordValidations() {
        User u = new User();
        u.setId(6L);
        u.setPassword(PasswordUtils.encode("old123"));
        when(userMapper.selectById(6L)).thenReturn(u);

        assertThrows(BusinessException.class,
                () -> userService.updateProfile(6L, "张同学", "10086", "a@b.com", null));
        assertThrows(BusinessException.class,
                () -> userService.updateProfile(6L, "张同学", "13900000001", "bad-email", null));
        assertThrows(BusinessException.class,
                () -> userService.changePassword(6L, "wrongold", "new12345"));

        userService.changePassword(6L, "old123", "new12345");
        assertTrue(PasswordUtils.matches("new12345", u.getPassword()));
        verify(userMapper).updateById(u);
    }
}
