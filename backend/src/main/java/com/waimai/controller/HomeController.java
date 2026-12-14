package com.waimai.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.waimai.common.Result;
import com.waimai.entity.Category;
import com.waimai.entity.Dish;
import com.waimai.entity.Merchant;
import com.waimai.mapper.CategoryMapper;
import com.waimai.mapper.DishMapper;
import com.waimai.mapper.MerchantMapper;
import com.waimai.mapper.ReviewMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 首页与店铺浏览接口（无需登录即可访问）
 */
@RestController
@RequestMapping("/api/home")
@RequiredArgsConstructor
public class HomeController {

    private final MerchantMapper merchantMapper;
    private final DishMapper dishMapper;
    private final CategoryMapper categoryMapper;
    private final ReviewMapper reviewMapper;

    /** 店铺列表，支持按店名/分类关键字搜索 */
    @GetMapping("/merchants")
    public Result<List<Merchant>> merchants(@RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Merchant> wrapper = new LambdaQueryWrapper<>();
        // 0=平台下架(隐藏)；1=营业中、2=休息中均可见，仅 1 可下单
        wrapper.in(Merchant::getStatus, 1, 2);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(Merchant::getShopName, keyword).or().like(Merchant::getCategory, keyword));
        }
        wrapper.orderByDesc(Merchant::getRating);
        List<Merchant> list = merchantMapper.selectList(wrapper);
        // 首页是匿名可访问的接口，不下发商家联系电话
        list.forEach(m -> m.setPhone(null));
        return Result.ok(list);
    }

    /** 店铺详情 */
    @GetMapping("/merchants/{id}")
    public Result<Merchant> detail(@PathVariable Long id) {
        Merchant merchant = merchantMapper.selectById(id);
        // 休息中(2)的店铺仍可查看，方便顾客等待恢复营业；下架(0)不可见
        if (merchant == null || merchant.getStatus() == null || merchant.getStatus() == 0) {
            return Result.error("店铺不存在或已歇业");
        }
        merchant.setPhone(null);
        return Result.ok(merchant);
    }

    /** 店铺菜品（仅上架），前端按分类分组展示 */
    @GetMapping("/merchants/{id}/dishes")
    public Result<List<Dish>> dishes(@PathVariable Long id,
                                     @RequestParam(required = false) String keyword) {
        LambdaQueryWrapper<Dish> wrapper = new LambdaQueryWrapper<Dish>()
                .eq(Dish::getMerchantId, id).eq(Dish::getStatus, 1)
                .orderByDesc(Dish::getSales);
        if (keyword != null && !keyword.isBlank()) {
            wrapper.like(Dish::getName, keyword);
        }
        return Result.ok(dishMapper.selectList(wrapper));
    }

    /** 店铺分类 */
    @GetMapping("/merchants/{id}/categories")
    public Result<List<Category>> categories(@PathVariable Long id) {
        return Result.ok(categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getMerchantId, id).eq(Category::getStatus, 1)
                .orderByAsc(Category::getSort)));
    }

    /** 店铺评价 */
    @GetMapping("/merchants/{id}/reviews")
    public Result<List<java.util.Map<String, Object>>> reviews(@PathVariable Long id) {
        return Result.ok(reviewMapper.listByMerchant(id));
    }
}
