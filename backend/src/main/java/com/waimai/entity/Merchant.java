package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 商家店铺表 */
@Data
@TableName("t_merchant")
public class Merchant {
    private Long id;
    private Long userId;
    private String shopName;
    private String shopDesc;
    private String logo;
    private String category;
    private String address;
    private String phone;
    private BigDecimal rating;
    private Integer status;       // 0-已关闭 1-营业中 2-休息中
    private LocalDateTime createTime;
}
