package com.waimai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.waimai.entity.Review;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

public interface ReviewMapper extends BaseMapper<Review> {

    /** 店铺评价列表（带用户昵称） */
    @Select("SELECT r.id, r.rating, r.content, r.create_time AS createTime, u.nickname " +
            "FROM t_review r JOIN t_user u ON u.id = r.user_id " +
            "WHERE r.merchant_id = #{merchantId} ORDER BY r.create_time DESC LIMIT 20")
    List<Map<String, Object>> listByMerchant(@Param("merchantId") Long merchantId);

    /** 店铺平均评分（无评价时按 5.0） */
    @Select("SELECT IFNULL(AVG(rating), 5.0) FROM t_review WHERE merchant_id = #{merchantId}")
    Double avgRating(@Param("merchantId") Long merchantId);
}
