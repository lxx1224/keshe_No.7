package com.waimai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.waimai.entity.Order;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

public interface OrderMapper extends BaseMapper<Order> {

    /** 调用存储过程：商家指定月份销售统计（订单数/总营业额/已完成单数） */
    @Select("CALL sp_merchant_month_sales(#{merchantId}, #{month})")
    Map<String, Object> monthSales(@Param("merchantId") Long merchantId, @Param("month") String month);

    /** 商家今日经营概况 */
    @Select("SELECT COUNT(*) AS orderCount, IFNULL(SUM(total_amount),0) AS turnover " +
            "FROM t_order WHERE merchant_id = #{merchantId} " +
            "AND create_time >= CURDATE() AND create_time < CURDATE() + INTERVAL 1 DAY " +
            "AND status IN (1,2,3,4)")
    Map<String, Object> todayStat(@Param("merchantId") Long merchantId);
}
