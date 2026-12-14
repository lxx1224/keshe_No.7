package com.waimai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.waimai.common.BusinessException;
import com.waimai.common.Result;
import com.waimai.entity.Cart;
import com.waimai.entity.Category;
import com.waimai.entity.Dish;
import com.waimai.entity.Merchant;
import com.waimai.entity.Order;
import com.waimai.entity.OrderItem;
import com.waimai.mapper.*;
import com.waimai.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 商家端接口：经营看板、订单处理、菜品/分类管理、店铺信息
 */
@RestController
@RequestMapping("/api/merchant")
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantMapper merchantMapper;
    private final DishMapper dishMapper;
    private final CategoryMapper categoryMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final CartMapper cartMapper;
    private final OrderService orderService;

    /** 取当前登录商家账号对应的店铺 */
    private Merchant mine(HttpServletRequest request) {
        Merchant merchant = merchantMapper.selectOne(new LambdaQueryWrapper<Merchant>()
                .eq(Merchant::getUserId, (Long) request.getAttribute("userId")));
        if (merchant == null) throw new BusinessException("未找到店铺信息，请联系管理员开通");
        return merchant;
    }

    /** 经营看板：今日概况、待处理订单数、指定月份销售统计(存储过程)、销量Top5 */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats(@RequestParam(required = false) String month,
                                             HttpServletRequest request) {
        Merchant merchant = mine(request);
        String targetMonth = (month == null || month.isBlank())
                ? LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"))
                : month.trim();
        if (!targetMonth.matches("^\\d{4}-(0[1-9]|1[0-2])$")) {
            return Result.error("月份格式应为 YYYY-MM");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("today", orderMapper.todayStat(merchant.getId()));
        result.put("pending", orderMapper.selectCount(new LambdaQueryWrapper<com.waimai.entity.Order>()
                .eq(com.waimai.entity.Order::getMerchantId, merchant.getId())
                .eq(com.waimai.entity.Order::getStatus, com.waimai.entity.Order.STATUS_PENDING)));
        result.put("making", orderMapper.selectCount(new LambdaQueryWrapper<com.waimai.entity.Order>()
                .eq(com.waimai.entity.Order::getMerchantId, merchant.getId())
                .eq(com.waimai.entity.Order::getStatus, com.waimai.entity.Order.STATUS_MAKING)));
        result.put("selectedMonth", targetMonth);
        result.put("monthSales", orderMapper.monthSales(merchant.getId(), targetMonth));
        result.put("topDishes", dishMapper.topSales(merchant.getId(), 5));
        result.put("dishCount", dishMapper.selectCount(new LambdaQueryWrapper<Dish>()
                .eq(Dish::getMerchantId, merchant.getId())));
        return Result.ok(result);
    }

    /** 店铺订单列表 */
    @GetMapping("/orders")
    public Result<List<Map<String, Object>>> orders(@RequestParam(required = false) Integer status,
                                                    HttpServletRequest request) {
        Merchant merchant = mine(request);
        return Result.ok(orderService.listWithItems(null, 1, merchant.getUserId(), status));
    }

    @PostMapping("/orders/{id}/accept")
    public Result<Void> accept(@PathVariable Long id, HttpServletRequest request) {
        orderService.accept(id, (Long) request.getAttribute("userId"));
        return Result.ok();
    }

    @PostMapping("/orders/{id}/deliver")
    public Result<Void> deliver(@PathVariable Long id, HttpServletRequest request) {
        orderService.deliver(id, (Long) request.getAttribute("userId"));
        return Result.ok();
    }

    /** 菜品列表（含下架） */
    @GetMapping("/dishes")
    public Result<List<Dish>> dishes(HttpServletRequest request) {
        Merchant merchant = mine(request);
        return Result.ok(dishMapper.selectList(new LambdaQueryWrapper<Dish>()
                .eq(Dish::getMerchantId, merchant.getId())
                .orderByAsc(Dish::getCategoryId).orderByDesc(Dish::getSales)));
    }

    /** 新增菜品 */
    @PostMapping("/dishes")
    public Result<Void> addDish(@RequestBody Dish dish, HttpServletRequest request) {
        Merchant merchant = mine(request);
        dish.setId(null);
        dish.setMerchantId(merchant.getId());
        if (dish.getName() == null || dish.getName().isBlank()) return Result.error("菜名不能为空");
        if (dish.getPrice() == null || dish.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return Result.error("价格必须大于0");
        }
        if (dish.getStatus() != null && dish.getStatus() != 0 && dish.getStatus() != 1) {
            return Result.error("菜品状态不正确");
        }
        checkCategory(dish.getCategoryId(), merchant.getId());
        // 销量只能由下单流程累加，禁止前端直接写入
        dish.setSales(0);
        if (dish.getStatus() == null) dish.setStatus(1);
        dishMapper.insert(dish);
        return Result.ok();
    }

    /** 修改菜品 */
    @PutMapping("/dishes")
    public Result<Void> updateDish(@RequestBody Dish dish, HttpServletRequest request) {
        Merchant merchant = mine(request);
        Dish db = dishMapper.selectById(dish.getId());
        if (db == null || !db.getMerchantId().equals(merchant.getId())) throw new BusinessException("菜品不存在");
        if (dish.getName() != null && dish.getName().isBlank()) return Result.error("菜名不能为空");
        if (dish.getPrice() != null && dish.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            return Result.error("价格必须大于0");
        }
        if (dish.getStatus() != null && dish.getStatus() != 0 && dish.getStatus() != 1) {
            return Result.error("菜品状态不正确");
        }
        if (dish.getCategoryId() != null) checkCategory(dish.getCategoryId(), merchant.getId());
        dish.setMerchantId(merchant.getId());
        // 销量属于系统统计字段，忽略请求中的值，避免刷榜
        dish.setSales(null);
        dishMapper.updateById(dish);
        return Result.ok();
    }

    /**
     * 删除菜品：若该菜品已出现在历史订单明细中，外键约束会阻止物理删除，
     * 此时改为下架（status=0），既保留历史订单数据完整性，又让顾客端不再展示。
     */
    @DeleteMapping("/dishes/{id}")
    public Result<Void> deleteDish(@PathVariable Long id, HttpServletRequest request) {
        Merchant merchant = mine(request);
        Dish db = dishMapper.selectById(id);
        if (db == null || !db.getMerchantId().equals(merchant.getId())) throw new BusinessException("菜品不存在");
        Long used = orderItemMapper.selectCount(new LambdaQueryWrapper<OrderItem>()
                .eq(OrderItem::getDishId, id));
        if (used != null && used > 0) {
            db.setStatus(0);
            dishMapper.updateById(db);
            return Result.ok();
        }
        // 没有历史订单时物理删除；先清掉购物车引用，避免 fk_cart_dish 外键阻止删除
        cartMapper.delete(new LambdaQueryWrapper<Cart>().eq(Cart::getDishId, id));
        dishMapper.deleteById(id);
        return Result.ok();
    }

    /** 校验分类存在且属于当前店铺，防止把菜品挂到别人的分类下 */
    private void checkCategory(Long categoryId, Long merchantId) {
        if (categoryId == null) throw new BusinessException("请选择菜品分类");
        Category category = categoryMapper.selectById(categoryId);
        if (category == null || !category.getMerchantId().equals(merchantId)) {
            throw new BusinessException("分类不存在");
        }
    }

    /** 分类列表 */
    @GetMapping("/categories")
    public Result<List<Category>> categories(HttpServletRequest request) {
        Merchant merchant = mine(request);
        return Result.ok(categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getMerchantId, merchant.getId()).orderByAsc(Category::getSort)));
    }

    @PostMapping("/categories")
    public Result<Void> addCategory(@RequestBody Category category, HttpServletRequest request) {
        Merchant merchant = mine(request);
        category.setId(null);
        category.setMerchantId(merchant.getId());
        if (category.getName() == null || category.getName().isBlank()) return Result.error("分类名不能为空");
        if (category.getStatus() != null && category.getStatus() != 0 && category.getStatus() != 1) {
            return Result.error("分类状态不正确");
        }
        if (category.getSort() == null) category.setSort(0);
        if (category.getStatus() == null) category.setStatus(1);
        categoryMapper.insert(category);
        return Result.ok();
    }

    @PutMapping("/categories")
    public Result<Void> updateCategory(@RequestBody Category category, HttpServletRequest request) {
        Merchant merchant = mine(request);
        Category db = categoryMapper.selectById(category.getId());
        if (db == null || !db.getMerchantId().equals(merchant.getId())) throw new BusinessException("分类不存在");
        if (category.getName() != null && category.getName().isBlank()) return Result.error("分类名不能为空");
        if (category.getStatus() != null && category.getStatus() != 0 && category.getStatus() != 1) {
            return Result.error("分类状态不正确");
        }
        category.setMerchantId(merchant.getId());
        categoryMapper.updateById(category);
        return Result.ok();
    }

    @DeleteMapping("/categories/{id}")
    public Result<Void> deleteCategory(@PathVariable Long id, HttpServletRequest request) {
        Merchant merchant = mine(request);
        Category db = categoryMapper.selectById(id);
        if (db == null || !db.getMerchantId().equals(merchant.getId())) throw new BusinessException("分类不存在");
        Long used = dishMapper.selectCount(new LambdaQueryWrapper<Dish>().eq(Dish::getCategoryId, id));
        if (used > 0) return Result.error("该分类下还有菜品，无法删除");
        categoryMapper.deleteById(id);
        return Result.ok();
    }

    /** 店铺信息查看与修改 */
    @GetMapping("/shop")
    public Result<Merchant> shop(HttpServletRequest request) {
        return Result.ok(mine(request));
    }

    @PutMapping("/shop")
    public Result<Void> updateShop(@RequestBody Merchant shop, HttpServletRequest request) {
        Merchant merchant = mine(request);
        if (shop.getShopName() != null && shop.getShopName().isBlank()) {
            throw new BusinessException("店铺名称不能为空");
        }
        merchant.setShopName(shop.getShopName() != null ? shop.getShopName() : merchant.getShopName());
        merchant.setShopDesc(shop.getShopDesc() != null ? shop.getShopDesc() : merchant.getShopDesc());
        merchant.setLogo(shop.getLogo() != null ? shop.getLogo() : merchant.getLogo());
        merchant.setCategory(shop.getCategory() != null ? shop.getCategory() : merchant.getCategory());
        merchant.setAddress(shop.getAddress() != null ? shop.getAddress() : merchant.getAddress());
        merchant.setPhone(shop.getPhone() != null ? shop.getPhone() : merchant.getPhone());
        // 商家只能切换“营业中/休息中”；下架（0）由平台管理员控制
        if (shop.getStatus() != null) {
            if (shop.getStatus() != 1 && shop.getStatus() != 2) {
                throw new BusinessException("营业状态只能设置为营业中或休息中");
            }
            merchant.setStatus(shop.getStatus());
        }
        merchantMapper.updateById(merchant);
        return Result.ok();
    }
}
