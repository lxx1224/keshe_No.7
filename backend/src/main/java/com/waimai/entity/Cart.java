package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/** 购物车表 */
@Data
@TableName("t_cart")
public class Cart {
    private Long id;
    private Long userId;
    private Long merchantId;
    private Long dishId;
    private Integer quantity;
    private LocalDateTime createTime;
}
