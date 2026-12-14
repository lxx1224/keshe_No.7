package com.waimai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.waimai.entity.Merchant;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

public interface MerchantMapper extends BaseMapper<Merchant> {

    /** 管理员统计：按商家汇总订单数与营业额（使用视图 v_merchant_stat） */
    @Select("SELECT * FROM v_merchant_stat ORDER BY turnover DESC")
    java.util.List<Map<String, Object>> statAll();
}
