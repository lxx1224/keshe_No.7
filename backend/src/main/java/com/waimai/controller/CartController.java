package com.waimai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.waimai.common.BusinessException;
import com.waimai.common.Result;
import com.waimai.entity.Cart;
import com.waimai.entity.Dish;
import com.waimai.entity.Merchant;
import com.waimai.mapper.CartMapper;
import com.waimai.mapper.DishMapper;
import com.waimai.mapper.MerchantMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 购物车接口
 */
@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartMapper cartMapper;
    private final DishMapper dishMapper;
    private final MerchantMapper merchantMapper;

    /** 购物车列表（按商家分组，附带菜品信息与金额合计） */
    @GetMapping("/list")
    public Result<List<Map<String, Object>>> list(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        List<Cart> carts = cartMapper.selectList(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).orderByDesc(Cart::getCreateTime));

        Map<Long, List<Cart>> byMerchant = carts.stream()
                .collect(Collectors.groupingBy(Cart::getMerchantId, LinkedHashMap::new, Collectors.toList()));

        // 批量取菜品和商家，避免逐项查询
        Set<Long> dishIds = carts.stream().map(Cart::getDishId).collect(Collectors.toSet());
        Map<Long, Dish> dishMap = dishIds.isEmpty() ? Collections.emptyMap()
                : dishMapper.selectBatchIds(dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, d -> d));
        Set<Long> merchantIds = byMerchant.keySet();
        Map<Long, Merchant> merchantMap = merchantIds.isEmpty() ? Collections.emptyMap()
                : merchantMapper.selectBatchIds(merchantIds).stream()
                .collect(Collectors.toMap(Merchant::getId, m -> m));

        List<Map<String, Object>> result = byMerchant.entrySet().stream().map(e -> {
            Merchant merchant = merchantMap.get(e.getKey());
            List<Map<String, Object>> items = e.getValue().stream().map(c -> {
                Dish dish = dishMap.get(c.getDishId());
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("cartId", c.getId());
                item.put("dishId", c.getDishId());
                item.put("name", dish == null ? "已失效菜品" : dish.getName());
                item.put("image", dish == null ? null : dish.getImage());
                item.put("price", dish == null ? BigDecimal.ZERO : dish.getPrice());
                item.put("quantity", c.getQuantity());
                item.put("status", dish == null ? 0 : dish.getStatus());
                return item;
            }).collect(Collectors.toList());
            BigDecimal total = items.stream()
                    .map(i -> ((BigDecimal) i.get("price")).multiply(BigDecimal.valueOf((Integer) i.get("quantity"))))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> group = new LinkedHashMap<>();
            group.put("merchantId", e.getKey());
            group.put("shopName", merchant == null ? "" : merchant.getShopName());
            group.put("items", items);
            group.put("total", total);
            return group;
        }).collect(Collectors.toList());
        return Result.ok(result);
    }

    @Data
    public static class CartAddDTO {
        private Long dishId;
        private Integer quantity = 1;
    }

    /** 加入购物车（同一菜品数量累加） */
    @PostMapping
    public Result<Void> add(@RequestBody CartAddDTO dto, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (dto.getDishId() == null) return Result.error("请选择菜品");
        Dish dish = dishMapper.selectById(dto.getDishId());
        if (dish == null || dish.getStatus() != 1) return Result.error("菜品不存在或已下架");
        Merchant merchant = merchantMapper.selectById(dish.getMerchantId());
        if (merchant == null || merchant.getStatus() != 1) return Result.error("商家已歇业，暂不能下单");
        // JSON 里显式传 null 会覆盖 DTO 的默认值，这里统一兜底
        int add = dto.getQuantity() == null ? 1 : Math.max(1, dto.getQuantity());

        Cart cart = cartMapper.selectOne(new LambdaQueryWrapper<Cart>()
                .eq(Cart::getUserId, userId).eq(Cart::getDishId, dto.getDishId()));
        if (cart == null) {
            cart = new Cart();
            cart.setUserId(userId);
            cart.setMerchantId(dish.getMerchantId());
            cart.setDishId(dto.getDishId());
            cart.setQuantity(add);
            cartMapper.insert(cart);
        } else {
            cart.setQuantity(cart.getQuantity() + add);
            cartMapper.updateById(cart);
        }
        return Result.ok();
    }

    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestParam Integer quantity, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        if (quantity == null) return Result.error("数量不能为空");
        Cart cart = cartMapper.selectById(id);
        if (cart == null || !cart.getUserId().equals(userId)) throw new BusinessException("购物车项不存在");
        if (quantity <= 0) {
            cartMapper.deleteById(id);
        } else {
            cart.setQuantity(quantity);
            cartMapper.updateById(cart);
        }
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> remove(@PathVariable Long id, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        Cart cart = cartMapper.selectById(id);
        if (cart == null || !cart.getUserId().equals(userId)) throw new BusinessException("购物车项不存在");
        cartMapper.deleteById(id);
        return Result.ok();
    }

    @DeleteMapping("/clear")
    public Result<Void> clear(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        cartMapper.delete(new LambdaQueryWrapper<Cart>().eq(Cart::getUserId, userId));
        return Result.ok();
    }
}
