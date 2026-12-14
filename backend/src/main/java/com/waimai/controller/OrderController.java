package com.waimai.controller;

import com.waimai.common.Result;
import com.waimai.entity.Order;
import com.waimai.service.OrderService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * 顾客订单接口：下单、支付、取消、确认收货、评价、查询
 */
@RestController
@RequestMapping("/api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Data
    public static class OrderCreateDTO {
        private Long merchantId;
        private Long addressId;
        private String remark;
        private Integer payMethod;
    }

    @PostMapping
    public Result<Order> create(@RequestBody OrderCreateDTO dto, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (dto.getMerchantId() == null || dto.getAddressId() == null) {
            return Result.error("参数不完整");
        }
        Order order = orderService.createOrder(userId, dto.getMerchantId(), dto.getAddressId(),
                dto.getRemark(), dto.getPayMethod());
        return Result.ok(order);
    }

    @Data
    public static class PayDTO {
        private Integer payMethod;
    }

    @PostMapping("/{id}/pay")
    public Result<Void> pay(@PathVariable Long id, @RequestBody(required = false) PayDTO dto,
                            HttpServletRequest request) {
        orderService.pay(id, (Long) request.getAttribute("userId"), dto == null ? null : dto.getPayMethod());
        return Result.ok();
    }

    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id, HttpServletRequest request) {
        orderService.cancel(id, (Long) request.getAttribute("userId"));
        return Result.ok();
    }

    @PostMapping("/{id}/confirm")
    public Result<Void> confirm(@PathVariable Long id, HttpServletRequest request) {
        orderService.confirm(id, (Long) request.getAttribute("userId"));
        return Result.ok();
    }

    @Data
    public static class ReviewDTO {
        private Integer rating;
        private String content;
    }

    @PostMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @RequestBody ReviewDTO dto, HttpServletRequest request) {
        orderService.review(id, (Long) request.getAttribute("userId"), dto.getRating(), dto.getContent());
        return Result.ok();
    }

    /** 我的订单列表 */
    @GetMapping("/my")
    public Result<List<Map<String, Object>>> my(@RequestParam(required = false) Integer status,
                                                HttpServletRequest request) {
        return Result.ok(orderService.listWithItems((Long) request.getAttribute("userId"),
                0, null, status));
    }
}
