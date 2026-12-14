package com.waimai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.waimai.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

public interface UserMapper extends BaseMapper<User> {

    /** 余额条件扣减（参数化绑定，防止并发超扣） */
    @Update("UPDATE t_user SET balance = balance - #{amount} WHERE id = #{userId} AND balance >= #{amount}")
    int deductBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    /** 余额退款（参数化绑定） */
    @Update("UPDATE t_user SET balance = balance + #{amount} WHERE id = #{userId}")
    int refundBalance(@Param("userId") Long userId, @Param("amount") BigDecimal amount);
}
