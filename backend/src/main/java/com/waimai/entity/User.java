package com.waimai.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 用户表 */
@Data
@TableName("t_user")
public class User {
    private Long id;
    private String username;
    private String password;      // BCrypt 摘要（兼容旧 SHA-256，登录后自动升级）
    private String nickname;
    private String phone;
    private String email;
    private String avatar;
    private Integer role;         // 0-顾客 1-商家 2-管理员
    private Integer status;       // 0-禁用 1-正常
    private BigDecimal balance;
    private LocalDateTime createTime;
}
