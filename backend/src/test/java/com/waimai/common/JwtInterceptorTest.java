package com.waimai.common;

import com.waimai.entity.User;
import com.waimai.mapper.UserMapper;
import com.waimai.utils.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * JwtInterceptor 单元测试：校验登录拦截、禁用账号立即失效、越权 403 控制
 */
@ExtendWith(MockitoExtension.class)
class JwtInterceptorTest {

    @Mock
    private UserMapper userMapper;

    private JwtUtils jwtUtils;
    private JwtInterceptor interceptor;

    @BeforeEach
    void setUp() {
        jwtUtils = new JwtUtils();
        ReflectionTestUtils.setField(jwtUtils, "key", "interceptor-test-secret-group7");
        ReflectionTestUtils.setField(jwtUtils, "expireHours", 72L);
        interceptor = new JwtInterceptor(jwtUtils, userMapper);
    }

    @Test
    void allowsPreflightOptionsAndRejectsMissingOrInvalidToken() throws Exception {
        MockHttpServletRequest opt = new MockHttpServletRequest("OPTIONS", "/api/order/my");
        MockHttpServletResponse optResp = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(opt, optResp, new Object()));

        MockHttpServletRequest noAuth = new MockHttpServletRequest("GET", "/api/order/my");
        MockHttpServletResponse noAuthResp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(noAuth, noAuthResp, new Object()));
        assertEquals(401, noAuthResp.getStatus());

        MockHttpServletRequest badAuth = new MockHttpServletRequest("GET", "/api/order/my");
        badAuth.addHeader("Authorization", "Bearer bad.token.value");
        MockHttpServletResponse badAuthResp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(badAuth, badAuthResp, new Object()));
        assertEquals(401, badAuthResp.getStatus());
    }

    @Test
    void disabledUserTokenIsRejectedImmediatelyWith401() throws Exception {
        String token = jwtUtils.createToken(7L, 0);
        User disabled = new User();
        disabled.setId(7L);
        disabled.setStatus(0);
        when(userMapper.selectById(7L)).thenReturn(disabled);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/cart/list");
        req.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse resp = new MockHttpServletResponse();

        assertFalse(interceptor.preHandle(req, resp, new Object()));
        assertEquals(401, resp.getStatus());
    }

    @Test
    void enforcesRoleIsolationForAdminAndMerchantEndpoints() throws Exception {
        String customerToken = jwtUtils.createToken(6L, 0);
        User customer = new User();
        customer.setId(6L);
        customer.setStatus(1);
        when(userMapper.selectById(6L)).thenReturn(customer);

        MockHttpServletRequest adminReq = new MockHttpServletRequest("GET", "/api/admin/stats");
        adminReq.addHeader("Authorization", "Bearer " + customerToken);
        MockHttpServletResponse adminResp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(adminReq, adminResp, new Object()));
        assertEquals(403, adminResp.getStatus());

        MockHttpServletRequest merchantReq = new MockHttpServletRequest("GET", "/api/merchant/stats");
        merchantReq.addHeader("Authorization", "Bearer " + customerToken);
        MockHttpServletResponse merchantResp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(merchantReq, merchantResp, new Object()));
        assertEquals(403, merchantResp.getStatus());

        String adminToken = jwtUtils.createToken(1L, 2);
        User admin = new User();
        admin.setId(1L);
        admin.setStatus(1);
        when(userMapper.selectById(1L)).thenReturn(admin);

        MockHttpServletRequest validAdminReq = new MockHttpServletRequest("GET", "/api/admin/stats");
        validAdminReq.addHeader("Authorization", "Bearer " + adminToken);
        MockHttpServletResponse validAdminResp = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(validAdminReq, validAdminResp, new Object()));
        assertEquals(1L, validAdminReq.getAttribute("userId"));
        assertEquals(2, validAdminReq.getAttribute("role"));
    }
}
