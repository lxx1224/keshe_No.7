package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 菜品表 */
@Data
@TableName("t_dish")
public class Dish {
    private Long id;
    private Long merchantId;
    private Long categoryId;
    private String name;
    private BigDecimal price;
    private String image;
    private String description;
    private Integer sales;
    private Integer status;       // 0-下架 1-在售
    private LocalDateTime createTime;
}
