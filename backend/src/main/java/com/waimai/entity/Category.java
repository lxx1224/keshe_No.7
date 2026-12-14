package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 菜品分类表 */
@Data
@TableName("t_category")
public class Category {
    private Long id;
    private Long merchantId;
    private String name;
    private Integer sort;
    private Integer status;
}
