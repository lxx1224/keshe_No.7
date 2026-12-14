package com.waimai.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.waimai.common.BusinessException;
import com.waimai.entity.*;
import com.waimai.mapper.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * OrderService 核心事务、并发防重/防超扣、状态机跃迁与退款回滚单元测试
 */
@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @BeforeAll
    static void initTableInfo() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Order.class);
        TableInfoHelper.initTableInfo(assistant, OrderItem.class);
        TableInfoHelper.initTableInfo(assistant, Cart.class);
        TableInfoHelper.initTableInfo(assistant, Review.class);
        TableInfoHelper.initTableInfo(assistant, Merchant.class);
    }

    @Mock private OrderMapper orderMapper;
    @Mock private OrderItemMapper orderItemMapper;
    @Mock private CartMapper cartMapper;
    @Mock private DishMapper dishMapper;
    @Mock private AddressMapper addressMapper;
    @Mock private MerchantMapper merchantMapper;
    @Mock private UserMapper userMapper;
    @Mock private ReviewMapper reviewMapper;
    @Mock private OrderStatusLogMapper orderStatusLogMapper;

    @InjectMocks
    private OrderService orderService;

    private Merchant openMerchant(Long id) {
        Merchant m = new Merchant();
        m.setId(id);
        m.setUserId(2L);
        m.setShopName("张记快餐店");
        m.setStatus(1);
        m.setRating(BigDecimal.valueOf(4.7));
        return m;
    }

    private Address userAddress(Long id, Long userId) {
        Address a = new Address();
        a.setId(id);
        a.setUserId(userId);
        a.setConsignee("张同学");
        a.setPhone("13900000001");
        a.setDetail("河北大学五四路校区");
        return a;
    }

    @Test
    void createOrderSuccessComputesTotalLogsAuditAndClearsCart() {
        when(merchantMapper.selectById(1L)).thenReturn(openMerchant(1L));
        when(addressMapper.selectById(10L)).thenReturn(userAddress(10L, 6L));

        Cart c1 = new Cart();
        c1.setId(1L);
        c1.setUserId(6L);
        c1.setMerchantId(1L);
        c1.setDishId(5L);
        c1.setQuantity(2);
        when(cartMapper.selectList(any())).thenReturn(List.of(c1));

        Dish d1 = new Dish();
        d1.setId(5L);
        d1.setMerchantId(1L);
        d1.setName("招牌卤肉饭");
        d1.setPrice(new BigDecimal("18.50"));
        d1.setStatus(1);
        when(dishMapper.selectBatchIds(any())).thenReturn(List.of(d1));

        when(orderMapper.insert(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(100L);
            return 1;
        });

        Order order = orderService.createOrder(6L, 1L, 10L, "少放辣", 1);

        assertEquals(new BigDecimal("37.00"), order.getTotalAmount());
        assertEquals(Order.STATUS_UNPAID, order.getStatus());
        assertEquals("张同学", order.getConsignee());
        verify(orderItemMapper, times(1)).insert(any(OrderItem.class));
        verify(orderStatusLogMapper, times(1)).insert(any(OrderStatusLog.class));
        verify(cartMapper, times(1)).delete(any());
    }

    @Test
    void createOrderRejectsIllegalPayMethodClosedShopEmptyCartAndOffShelfDish() {
        assertThrows(BusinessException.class,
                () -> orderService.createOrder(6L, 1L, 10L, null, 99));

        Merchant closed = openMerchant(1L);
        closed.setStatus(2);
        when(merchantMapper.selectById(1L)).thenReturn(closed);
        assertThrows(BusinessException.class,
                () -> orderService.createOrder(6L, 1L, 10L, null, 1));

        when(merchantMapper.selectById(1L)).thenReturn(openMerchant(1L));
        when(addressMapper.selectById(10L)).thenReturn(userAddress(10L, 6L));
        when(cartMapper.selectList(any())).thenReturn(Collections.emptyList());
        assertThrows(BusinessException.class,
                () -> orderService.createOrder(6L, 1L, 10L, null, 1));

        Cart c = new Cart();
        c.setUserId(6L);
        c.setMerchantId(1L);
        c.setDishId(9L);
        c.setQuantity(1);
        Dish off = new Dish();
        off.setId(9L);
        off.setName("下架菜");
        off.setStatus(0);
        when(cartMapper.selectList(any())).thenReturn(List.of(c));
        when(dishMapper.selectBatchIds(any())).thenReturn(List.of(off));
        assertThrows(BusinessException.class,
                () -> orderService.createOrder(6L, 1L, 10L, null, 1));
    }

    @Test
    void payWithBalanceChecksConcurrencyAndInsufficientBalance() {
        Order order = new Order();
        order.setId(101L);
        order.setUserId(6L);
        order.setStatus(Order.STATUS_UNPAID);
        order.setPayMethod(1);
        order.setTotalAmount(new BigDecimal("30.00"));
        when(orderMapper.selectById(101L)).thenReturn(order);

        User user = new User();
        user.setId(6L);
        user.setBalance(new BigDecimal("52.00"));
        when(userMapper.selectById(6L)).thenReturn(user);
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        when(userMapper.deductBalance(6L, new BigDecimal("30.00"))).thenReturn(1);

        orderService.pay(101L, 6L, 1);
        verify(userMapper).deductBalance(6L, new BigDecimal("30.00"));
        verify(orderStatusLogMapper).insert(any(OrderStatusLog.class));

        // 并发冲突：状态已被其他线程改写
        when(orderMapper.update(isNull(), any())).thenReturn(0);
        assertThrows(BusinessException.class, () -> orderService.pay(101L, 6L, 1));

        // 余额不足拦截
        when(orderMapper.update(isNull(), any())).thenReturn(1);
        user.setBalance(new BigDecimal("10.00"));
        assertThrows(BusinessException.class, () -> orderService.pay(101L, 6L, 1));
    }

    @Test
    void cancelPaidPendingOrderRefundsBalanceAndRollbacksSales() {
        Order order = new Order();
        order.setId(102L);
        order.setUserId(6L);
        order.setStatus(Order.STATUS_PENDING);
        order.setPayMethod(1);
        order.setTotalAmount(new BigDecimal("25.00"));
        when(orderMapper.selectById(102L)).thenReturn(order);
        when(orderMapper.update(isNull(), any())).thenReturn(1);

        OrderItem item = new OrderItem();
        item.setOrderId(102L);
        item.setDishId(5L);
        item.setQuantity(2);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item));

        orderService.cancel(102L, 6L);

        verify(userMapper).refundBalance(6L, new BigDecimal("25.00"));
        verify(dishMapper).rollbackSales(5L, 2);
        verify(orderStatusLogMapper).insert(any(OrderStatusLog.class));

        // 制作中不可取消
        order.setStatus(Order.STATUS_MAKING);
        assertThrows(BusinessException.class, () -> orderService.cancel(102L, 6L));
    }

    @Test
    void merchantAcceptDeliverAndCustomerConfirmReviewFlow() {
        Order order = new Order();
        order.setId(103L);
        order.setUserId(6L);
        order.setMerchantId(1L);
        order.setStatus(Order.STATUS_PENDING);
        when(orderMapper.selectById(103L)).thenReturn(order);
        when(merchantMapper.selectOne(any())).thenReturn(openMerchant(1L));
        when(orderMapper.update(isNull(), any())).thenReturn(1);

        orderService.accept(103L, 2L);

        order.setStatus(Order.STATUS_MAKING);
        orderService.deliver(103L, 2L);

        order.setStatus(Order.STATUS_DELIVERING);
        orderService.confirm(103L, 6L);

        order.setStatus(Order.STATUS_FINISHED);
        when(reviewMapper.selectCount(any())).thenReturn(0L);
        when(reviewMapper.avgRating(1L)).thenReturn(4.84);
        Merchant m = openMerchant(1L);
        when(merchantMapper.selectById(1L)).thenReturn(m);

        orderService.review(103L, 6L, 5, "出餐很快");

        ArgumentCaptor<Merchant> mCap = ArgumentCaptor.forClass(Merchant.class);
        verify(merchantMapper).updateById(mCap.capture());
        assertEquals(BigDecimal.valueOf(4.8), mCap.getValue().getRating());

        // 重复评价拦截
        when(reviewMapper.selectCount(any())).thenReturn(1L);
        assertThrows(BusinessException.class, () -> orderService.review(103L, 6L, 5, "再评一次"));
    }
}
