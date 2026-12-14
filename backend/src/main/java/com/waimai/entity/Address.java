package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 收货地址表 */
@Data
@TableName("t_address")
public class Address {
    private Long id;
    private Long userId;
    private String consignee;
    private String phone;
    private String detail;
    private Integer isDefault;
}
