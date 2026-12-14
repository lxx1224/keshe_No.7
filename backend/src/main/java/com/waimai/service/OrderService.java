package com.waimai.service;

import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.waimai.common.BusinessException;
import com.waimai.entity.*;
import com.waimai.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 订单业务：下单（事务）、支付（模拟）、取消、接单、配送、完成、评价
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartMapper cartMapper;
    private final DishMapper dishMapper;
    private final AddressMapper addressMapper;
    private final MerchantMapper merchantMapper;
    private final UserMapper userMapper;
    private final ReviewMapper reviewMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;

    /**
     * 从购物车创建订单（同一商家的所有购物车项合并为一单）
     * 事务保证：订单、订单明细、清空购物车要么全部成功，要么全部回滚
     */
    @Transactional(rollbackFor = Exception.class)
    public Order createOrder(Long userId, Long merchantId, Long addressId, String remark, Integer payMethod) {
        if (payMethod != null && (payMethod < 1 || payMethod > 3)) {
            throw new BusinessException("支付方式不正确");
        }
        if (remark != null && remark.length() > 200) {
            throw new BusinessException("订单备注不能超过200字");
        }
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null || merchant.getStatus() != 1) {
            throw new BusinessException("商家不存在或已歇业");
        }
        Address address = addressMapper.selectById(addressId);
        if (address == null || !address.getUserId().equals(userId)) {
            throw new BusinessException("收货地址无效");
        }
        // FOR UPDATE 锁住购物车行，避免同一购物车被并发提交生成两笔订单
        List<Cart> carts = cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).eq(Cart::getMerchantId, merchantId)
                .last("FOR UPDATE"));
        if (carts.isEmpty()) {
            throw new BusinessException("购物车为空，请先挑选菜品");
        }

        // 批量取菜品，避免逐行查询
        List<Long> dishIds = carts.stream().map(Cart::getDishId).distinct().collect(Collectors.toList());
        Map<Long, Dish> dishMap = dishMapper.selectBatchIds(dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, d -> d));
        BigDecimal total = BigDecimal.ZERO;
        // 先校验菜品并计算总金额，再落库（total_amount 非空约束）
        for (Cart cart : carts) {
            Dish dish = dishMap.get(cart.getDishId());
            if (dish == null || dish.getStatus() != 1) {
                throw new BusinessException("菜品[" + (dish == null ? cart.getDishId() : dish.getName()) + "]已下架，请重新选购");
            }
            total = total.add(dish.getPrice().multiply(BigDecimal.valueOf(cart.getQuantity())));
        }

        Order order = new Order();
        // 订单号 = WM + 时间戳 + 4位随机数；同一秒内并发下单概率极低，
        // 万一撞上唯一键，由全局异常处理器返回"数据已存在，请勿重复提交"
        order.setOrderNo("WM" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + RandomUtil.randomNumbers(4));
        order.setUserId(userId);
        order.setMerchantId(merchantId);
        order.setConsignee(address.getConsignee());
        order.setConsigneePhone(address.getPhone());
        order.setDeliveryAddress(address.getDetail());
        order.setRemark(remark);
        order.setPayMethod(payMethod);
        order.setStatus(Order.STATUS_UNPAID);
        order.setTotalAmount(total);
        orderMapper.insert(order);
        logStatus(order.getId(), null, Order.STATUS_UNPAID, userId, 0, "创建订单");

        for (Cart cart : carts) {
            Dish dish = dishMap.get(cart.getDishId());
            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setDishId(dish.getId());
            item.setDishName(dish.getName());
            item.setPrice(dish.getPrice());
            item.setQuantity(cart.getQuantity());
            item.setSubtotal(dish.getPrice().multiply(BigDecimal.valueOf(cart.getQuantity())));
            orderItemMapper.insert(item);           // 触发器 trg_item_sales 自动累加销量
        }
        cartMapper.delete(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).eq(Cart::getMerchantId, merchantId));
        return order;
    }

    /** 支付（模拟）：余额支付会真实扣减账户余额 */
    @Transactional(rollbackFor = Exception.class)
    public void pay(Long orderId, Long userId, Integer payMethod) {
        Order order = mustGet(orderId);
        if (!order.getUserId().equals(userId)) throw new BusinessException("无权操作该订单");
        if (order.getStatus() != Order.STATUS_UNPAID) throw new BusinessException("订单状态不支持支付");
        if (payMethod != null) {
            if (payMethod < 1 || payMethod > 3) throw new BusinessException("支付方式不正确");
            order.setPayMethod(payMethod);
        }
        if (order.getPayMethod() == null) throw new BusinessException("请选择支付方式");
        // 兼容历史脏数据：下单时写入的支付方式也必须合法
        if (order.getPayMethod() < 1 || order.getPayMethod() > 3) {
            throw new BusinessException("支付方式不正确");
        }

        // 状态条件更新：并发重复支付时只有一次能成功，余额也只扣一次
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, Order.STATUS_UNPAID)
                .set(Order::getStatus, Order.STATUS_PENDING)
                .set(Order::getPayMethod, order.getPayMethod())
                .set(Order::getPayTime, LocalDateTime.now()));
        if (rows == 0) throw new BusinessException("订单状态已变化，请刷新后重试");
        logStatus(orderId, Order.STATUS_UNPAID, Order.STATUS_PENDING, userId, 0, "支付成功");

        if (order.getPayMethod() == 1) {
            User user = userMapper.selectById(userId);
            if (user == null) throw new BusinessException("用户不存在");
            if (user.getBalance().compareTo(order.getTotalAmount()) < 0) {
                throw new BusinessException("账户余额不足，请选择在线支付方式");
            }
            // 条件更新：余额充足才扣减，避免并发支付重复扣款/扣成负数
            int paid = userMapper.deductBalance(userId, order.getTotalAmount());
            if (paid == 0) throw new BusinessException("账户余额不足，请选择在线支付方式");
        }
    }

    /** 用户取消订单：待支付/待接单可取消；已支付且用余额支付的自动退款 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long orderId, Long userId) {
        Order order = mustGet(orderId);
        if (!order.getUserId().equals(userId)) throw new BusinessException("无权操作该订单");
        if (order.getStatus() != Order.STATUS_UNPAID && order.getStatus() != Order.STATUS_PENDING) {
            throw new BusinessException("当前状态不可取消");
        }
        // 状态条件更新：并发下只有一个请求能把订单从原状态改为已取消，退款只执行一次
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, order.getStatus())
                .set(Order::getStatus, Order.STATUS_CANCELED));
        if (rows == 0) throw new BusinessException("订单状态已变化，请刷新后重试");
        logStatus(orderId, order.getStatus(), Order.STATUS_CANCELED, userId, 0, "用户取消订单");

        if (order.getStatus() == Order.STATUS_PENDING && order.getPayMethod() != null && order.getPayMethod() == 1) {
            userMapper.refundBalance(userId, order.getTotalAmount());
        }

        // 下单时 trg_item_sales 已累加销量，取消订单需回滚，避免“取消订单也算销量”
        List<OrderItem> items = orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getOrderId, orderId));
        for (OrderItem item : items) {
            dishMapper.rollbackSales(item.getDishId(), item.getQuantity());
        }
    }

    /** 用户确认收货：配送中 → 已完成 */
    @Transactional(rollbackFor = Exception.class)
    public void confirm(Long orderId, Long userId) {
        Order order = mustGet(orderId);
        if (!order.getUserId().equals(userId)) throw new BusinessException("无权操作该订单");
        if (order.getStatus() != Order.STATUS_DELIVERING) throw new BusinessException("订单尚未配送，无法确认收货");
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, Order.STATUS_DELIVERING)
                .set(Order::getStatus, Order.STATUS_FINISHED)
                .set(Order::getFinishTime, LocalDateTime.now()));
        if (rows == 0) throw new BusinessException("订单状态已变化，请刷新后重试");
        logStatus(orderId, Order.STATUS_DELIVERING, Order.STATUS_FINISHED, userId, 0, "确认收货");
    }

    /** 商家接单：待接单 → 制作中 */
    @Transactional(rollbackFor = Exception.class)
    public void accept(Long orderId, Long merchantUserId) {
        Order order = mustGet(orderId);
        checkOwner(order, merchantUserId);
        if (order.getStatus() != Order.STATUS_PENDING) throw new BusinessException("订单状态不支持接单");
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, Order.STATUS_PENDING)
                .set(Order::getStatus, Order.STATUS_MAKING));
        if (rows == 0) throw new BusinessException("订单状态已变化，请刷新后重试");
        logStatus(orderId, Order.STATUS_PENDING, Order.STATUS_MAKING, merchantUserId, 1, "商家接单");
    }

    /** 商家出餐：制作中 → 配送中 */
    @Transactional(rollbackFor = Exception.class)
    public void deliver(Long orderId, Long merchantUserId) {
        Order order = mustGet(orderId);
        checkOwner(order, merchantUserId);
        if (order.getStatus() != Order.STATUS_MAKING) throw new BusinessException("订单尚未在制作中");
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<Order>()
                .eq(Order::getId, orderId)
                .eq(Order::getStatus, Order.STATUS_MAKING)
                .set(Order::getStatus, Order.STATUS_DELIVERING));
        if (rows == 0) throw new BusinessException("订单状态已变化，请刷新后重试");
        logStatus(orderId, Order.STATUS_MAKING, Order.STATUS_DELIVERING, merchantUserId, 1, "商家出餐");
    }

    /** 评价订单（一单一次），并同步刷新店铺平均评分 */
    @Transactional(rollbackFor = Exception.class)
    public void review(Long orderId, Long userId, Integer rating, String content) {
        Order order = mustGet(orderId);
        if (!order.getUserId().equals(userId)) throw new BusinessException("无权操作该订单");
        if (order.getStatus() != Order.STATUS_FINISHED) throw new BusinessException("订单完成后才能评价");
        Long exists = reviewMapper.selectCount(new LambdaQueryWrapper<Review>().eq(Review::getOrderId, orderId));
        if (exists > 0) throw new BusinessException("该订单已评价过");
        if (rating == null || rating < 1 || rating > 5) throw new BusinessException("评分需在1~5星之间");
        if (content != null && content.length() > 500) throw new BusinessException("评价内容不能超过500字");

        Review review = new Review();
        review.setOrderId(orderId);
        review.setUserId(userId);
        review.setMerchantId(order.getMerchantId());
        review.setRating(rating);
        review.setContent(content);
        reviewMapper.insert(review);

        // 数据库聚合平均评分，避免把该店全部评价加载到内存
        Double avg = reviewMapper.avgRating(order.getMerchantId());
        double avgValue = avg == null ? 5.0 : avg;
        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        merchant.setRating(BigDecimal.valueOf(Math.round(avgValue * 10) / 10.0));
        merchantMapper.updateById(merchant);
    }

    /** 订单列表（附带明细与店铺名），按角色过滤 */
    public List<Map<String, Object>> listWithItems(Long userId, Integer role,
                                                   Long merchantId, Integer status) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();
        if (role != null && role == 1) {
            Merchant mine = merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>()
                    .eq(Merchant::getUserId, merchantId));
            if (mine == null) throw new BusinessException("未找到店铺信息，请联系管理员开通");
            wrapper.eq(Order::getMerchantId, mine.getId());
        } else {
            wrapper.eq(Order::getUserId, userId);
        }
        if (status != null) wrapper.eq(Order::getStatus, status);
        wrapper.orderByDesc(Order::getCreateTime);
        List<Order> orders = orderMapper.selectList(wrapper);

        // 一次查出所有已评价订单号，避免逐单查询
        List<Long> orderIds = orders.stream().map(Order::getId).collect(Collectors.toList());
        Set<Long> reviewedIds = orderIds.isEmpty() ? Collections.emptySet()
                : reviewMapper.selectList(new LambdaQueryWrapper<Review>()
                        .in(Review::getOrderId, orderIds))
                .stream().map(Review::getOrderId).collect(Collectors.toSet());

        // 一次查出所有订单明细，按订单分组，避免逐单查询
        Map<Long, List<OrderItem>> itemsByOrder = orderIds.isEmpty()
                ? Collections.emptyMap()
                : orderItemMapper.selectList(new LambdaQueryWrapper<OrderItem>()
                        .in(OrderItem::getOrderId, orderIds))
                .stream().collect(Collectors.groupingBy(OrderItem::getOrderId));

        Map<Long, String> shopNames = merchantMapper.selectList(null).stream()
                .collect(Collectors.toMap(Merchant::getId, Merchant::getShopName));
        return orders.stream().map(o -> {
            Map<String, Object> vo = new java.util.LinkedHashMap<>();
            vo.put("id", o.getId());
            vo.put("orderNo", o.getOrderNo());
            vo.put("userId", o.getUserId());
            vo.put("merchantId", o.getMerchantId());
            vo.put("shopName", shopNames.getOrDefault(o.getMerchantId(), ""));
            vo.put("consignee", o.getConsignee());
            vo.put("consigneePhone", o.getConsigneePhone());
            vo.put("deliveryAddress", o.getDeliveryAddress());
            vo.put("totalAmount", o.getTotalAmount());
            vo.put("status", o.getStatus());
            vo.put("remark", o.getRemark());
            vo.put("payMethod", o.getPayMethod());
            vo.put("createTime", o.getCreateTime());
            vo.put("payTime", o.getPayTime());
            vo.put("finishTime", o.getFinishTime());
            vo.put("reviewed", reviewedIds.contains(o.getId()));
            vo.put("items", itemsByOrder.getOrDefault(o.getId(), Collections.emptyList()));
            return vo;
        }).collect(Collectors.toList());
    }

    /** 记录订单状态流转，供审计与问题追踪 */
    private void logStatus(Long orderId, Integer fromStatus, Integer toStatus,
                           Long operatorId, Integer operatorRole, String remark) {
        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorId(operatorId);
        log.setOperatorRole(operatorRole);
        log.setRemark(remark);
        orderStatusLogMapper.insert(log);
    }

    private Order mustGet(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) throw new BusinessException("订单不存在");
        return order;
    }

    /** 校验订单是否属于该商家账号的店铺 */
    private void checkOwner(Order order, Long merchantUserId) {
        Merchant mine = merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getUserId, merchantUserId));
        if (mine == null || !mine.getId().equals(order.getMerchantId())) {
            throw new BusinessException("无权操作该订单");
        }
    }
}
