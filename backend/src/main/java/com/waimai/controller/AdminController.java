package com.waimai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.waimai.common.Result;
import com.waimai.entity.Merchant;
import com.waimai.entity.Order;
import com.waimai.entity.OrderStatusLog;
import com.waimai.entity.User;
import com.waimai.mapper.MerchantMapper;
import com.waimai.mapper.OrderMapper;
import com.waimai.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理员接口：平台统计、用户管理、商家管理、订单总览
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserMapper userMapper;
    private final MerchantMapper merchantMapper;
    private final OrderMapper orderMapper;
    private final com.waimai.mapper.DishMapper dishMapper;
    private final com.waimai.mapper.OrderItemMapper orderItemMapper;
    private final com.waimai.mapper.OrderStatusLogMapper orderStatusLogMapper;

    /** 平台总览统计 */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userCount", userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getRole, 0)));
        result.put("merchantCount", merchantMapper.selectCount(null));
        result.put("dishCount", dishMapper.selectCount(null));
        result.put("orderCount", orderMapper.selectCount(null));
        LocalDate today = LocalDate.now();
        result.put("todayOrders", orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .ge(Order::getCreateTime, today.atStartOfDay())
                .lt(Order::getCreateTime, today.plusDays(1).atStartOfDay())));
        // 平台累计营业额（不含待支付与已取消）
        Map<String, Object> turnover = orderMapper.selectMaps(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Order>()
                .select("IFNULL(SUM(total_amount),0) AS total").in("status", 1, 2, 3, 4)).get(0);
        result.put("turnover", ((BigDecimal) turnover.get("total")));
        result.put("merchants", merchantMapper.statAll());   // 视图 v_merchant_stat
        return Result.ok(result);
    }

    /** 商家列表（可搜索），附带账号状态 */
    @GetMapping("/merchants")
    public Result<Page<Map<String, Object>>> merchants(@RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(defaultValue = "10") long size,
                                                       @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(Merchant::getShopName, keyword).or().like(Merchant::getCategory, keyword);
        }
        wrapper.orderByAsc(Merchant::getId);
        Page<Merchant> merchants = merchantMapper.selectPage(new Page<>(page, size), wrapper);

        // 一次查出本页商家的账号，避免逐条查询
        java.util.List<Long> userIds = merchants.getRecords().stream()
                .map(Merchant::getUserId).distinct()
                .collect(java.util.stream.Collectors.toList());
        java.util.Map<Long, User> userMap = userIds.isEmpty() ? java.util.Collections.emptyMap()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, u -> u));

        Page<Map<String, Object>> result = new Page<>(page, size);
        result.setTotal(merchants.getTotal());
        result.setRecords(merchants.getRecords().stream().map(m -> {
            Map<String, Object> vo = new LinkedHashMap<>();
            vo.put("id", m.getId());
            vo.put("shopName", m.getShopName());
            vo.put("category", m.getCategory());
            vo.put("address", m.getAddress());
            vo.put("phone", m.getPhone());
            vo.put("rating", m.getRating());
            vo.put("status", m.getStatus());
            User account = userMap.get(m.getUserId());
            vo.put("username", account == null ? "" : account.getUsername());
            vo.put("accountStatus", account == null ? 0 : account.getStatus());
            vo.put("userId", m.getUserId());
            return vo;
        }).collect(java.util.stream.Collectors.toList()));
        return Result.ok(result);
    }

    /** 启用/停用商家账号 */
    @PutMapping("/merchants/{id}/account-status")
    public Result<Void> merchantAccount(@PathVariable Long id, @RequestParam Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            return Result.error("账号状态只能是0(禁用)或1(正常)");
        }
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) return Result.error("商家不存在");
        User account = userMapper.selectById(merchant.getUserId());
        if (account != null) {
            account.setStatus(status);
            userMapper.updateById(account);
        }
        return Result.ok();
    }

    /** 店铺营业状态调整（下架/营业中/休息中） */
    @PutMapping("/merchants/{id}/status")
    public Result<Void> merchantStatus(@PathVariable Long id, @RequestParam Integer status) {
        if (status == null || status < 0 || status > 2) {
            return Result.error("营业状态只能是0(下架)、1(营业中)或2(休息中)");
        }
        Merchant merchant = merchantMapper.selectById(id);
        if (merchant == null) return Result.error("商家不存在");
        merchant.setStatus(status);
        merchantMapper.updateById(merchant);
        return Result.ok();
    }

    /** 平台订单总览（分页，最新在前，可按状态筛选） */
    @GetMapping("/orders")
    public Result<Page<Order>> orders(@RequestParam(defaultValue = "1") long page,
                                      @RequestParam(defaultValue = "10") long size,
                                      @RequestParam(required = false) Integer status) {
        LambdaQueryWrapper<Order> wrapper = new LambdaQueryWrapper<>();
        if (status != null) wrapper.eq(Order::getStatus, status);
        wrapper.orderByDesc(Order::getCreateTime);
        Page<Order> result = orderMapper.selectPage(new Page<>(page, size), wrapper);
        java.util.Map<Long, String> shopNames = merchantMapper.selectList(null).stream()
                .collect(java.util.stream.Collectors.toMap(Merchant::getId, Merchant::getShopName));
        java.util.List<Long> orderIds = result.getRecords().stream()
                .map(Order::getId).collect(java.util.stream.Collectors.toList());
        java.util.Map<Long, java.util.List<com.waimai.entity.OrderItem>> itemsByOrder = orderIds.isEmpty()
                ? java.util.Collections.emptyMap()
                : orderItemMapper.selectList(new LambdaQueryWrapper<com.waimai.entity.OrderItem>()
                        .in(com.waimai.entity.OrderItem::getOrderId, orderIds))
                .stream().collect(java.util.stream.Collectors.groupingBy(com.waimai.entity.OrderItem::getOrderId));
        result.getRecords().forEach(o -> {
            o.setShopName(shopNames.getOrDefault(o.getMerchantId(), ""));
            o.setItems(itemsByOrder.getOrDefault(o.getId(), java.util.Collections.emptyList()));
        });
        return Result.ok(result);
    }

    /** 订单状态流转日志（审计） */
    @GetMapping("/orders/{id}/logs")
    public Result<java.util.List<OrderStatusLog>> orderLogs(@PathVariable Long id) {
        return Result.ok(orderStatusLogMapper.selectList(new LambdaQueryWrapper<OrderStatusLog>()
                .eq(OrderStatusLog::getOrderId, id)
                .orderByAsc(OrderStatusLog::getCreateTime)));
    }

    /** 平台用户列表（分页，可搜索） */
    @GetMapping("/users")
    public Result<Page<User>> users(@RequestParam(defaultValue = "1") long page,
                                    @RequestParam(defaultValue = "10") long size,
                                    @RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) Integer role) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(User::getNickname, keyword).or().like(User::getUsername, keyword)
                    .or().like(User::getPhone, keyword));
        }
        if (role != null) wrapper.eq(User::getRole, role);
        wrapper.orderByAsc(User::getId);
        Page<User> result = userMapper.selectPage(new Page<>(page, size), wrapper);
        result.getRecords().forEach(u -> u.setPassword(null));
        return Result.ok(result);
    }

    /** 启用/停用用户账号（管理员账号不可禁用） */
    @PutMapping("/users/{id}/status")
    public Result<Void> userStatus(@PathVariable Long id, @RequestParam Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            return Result.error("账号状态只能是0(禁用)或1(正常)");
        }
        User user = userMapper.selectById(id);
        if (user == null) return Result.error("用户不存在");
        if (user.getRole() != null && user.getRole() == 2) return Result.error("不能禁用管理员账号");
        user.setStatus(status);
        userMapper.updateById(user);
        return Result.ok();
    }
}
