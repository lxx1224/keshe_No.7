package com.waimai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 外卖订餐系统启动类
 * 2026 数据库原理课程设计 - 校园外卖订餐系统（第 7 组）
 */
@SpringBootApplication
@MapperScan("com.waimai.mapper")
public class WaimaiApplication {
    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(WaimaiApplication.class, args);
        String port = context.getEnvironment().getProperty("local.server.port",
                context.getEnvironment().getProperty("server.port", "8080"));
        System.out.println(">>> 乐享外卖后端启动成功: http://localhost:" + port);
    }
}
