package com.waimai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.waimai.entity.Dish;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

public interface DishMapper extends BaseMapper<Dish> {

    /** 商家端看板：销量 Top 菜品 */
    @Select("SELECT name, sales, price FROM t_dish WHERE merchant_id = #{merchantId} ORDER BY sales DESC LIMIT #{limit}")
    List<Map<String, Object>> topSales(@Param("merchantId") Long merchantId, @Param("limit") int limit);

    /** 取消订单时回滚菜品销量（参数化绑定，不低于 0） */
    @Update("UPDATE t_dish SET sales = GREATEST(sales - #{quantity}, 0) WHERE id = #{dishId}")
    int rollbackSales(@Param("dishId") Long dishId, @Param("quantity") Integer quantity);
}
