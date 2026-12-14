package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/** 评价表 */
@Data
@TableName("t_review")
public class Review {
    private Long id;
    private Long orderId;
    private Long userId;
    private Long merchantId;
    private Integer rating;       // 1~5
    private String content;
    private LocalDateTime createTime;
}
