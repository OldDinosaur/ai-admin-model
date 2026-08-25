package com.example.sys;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 后台管理系统模板启动类。
 * 说明：各 Mapper 接口均以 {@code @Mapper} 注解注册，故此处不使用 @MapperScan，
 * 避免把 AiTool 等普通接口误当作 Mapper 注册。
 */
@EnableAsync
@EnableScheduling
@ConfigurationPropertiesScan
@SpringBootApplication
public class SysApplication {

    public static void main(String[] args) {
        SpringApplication.run(SysApplication.class, args);
        System.out.println("""

            ==========================================================
              后台管理系统模板 启动成功
              接口文档 (Swagger): http://localhost:8081/api/swagger-ui.html
              默认账号: admin / admin123    (普通账号: user / user123)
            ==========================================================
            """);
    }
}
