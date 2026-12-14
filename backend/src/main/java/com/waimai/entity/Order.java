package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 订单表 */
@Data
@TableName("t_order")
public class Order {
    public static final int STATUS_UNPAID = 0;    // 待支付
    public static final int STATUS_PENDING = 1;   // 待接单(已支付)
    public static final int STATUS_MAKING = 2;    // 制作中
    public static final int STATUS_DELIVERING = 3;// 配送中
    public static final int STATUS_FINISHED = 4;  // 已完成
    public static final int STATUS_CANCELED = 5;  // 已取消

    private Long id;
    private String orderNo;
    private Long userId;
    private Long merchantId;
    private String consignee;
    private String consigneePhone;
    private String deliveryAddress;
    private BigDecimal totalAmount;
    private Integer status;
    private String remark;
    private Integer payMethod;    // 1-余额 2-微信(模拟) 3-支付宝(模拟)
    private LocalDateTime payTime;
    private LocalDateTime finishTime;
    private LocalDateTime createTime;

    /** 非表字段：管理端订单列表展示店铺名 */
    @TableField(exist = false)
    private String shopName;

    /** 非表字段：管理端订单展开展示明细 */
    @TableField(exist = false)
    private java.util.List<OrderItem> items;
}
