package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 订单状态流转日志 */
@Data
@TableName("t_order_status_log")
public class OrderStatusLog {
    private Long id;
    private Long orderId;
    private Integer fromStatus;
    private Integer toStatus;
    private Long operatorId;
    private Integer operatorRole;   // 0-顾客 1-商家 2-管理员/系统
    private String remark;
    private LocalDateTime createTime;
}
