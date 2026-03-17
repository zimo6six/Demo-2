package com.bank.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 银行服务 Spring Boot 启动类
 *
 * Demo 3 — Self-healing 故障自动修复
 *
 * 项目包含两套代码：
 *  ① 当前目录（健康版本）：正常运行的基准版本
 *  ② bank-service-buggy/（故障版本）：注入了 3 个 Bug，供 /self-heal 演示使用
 */
@SpringBootApplication
public class BankServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankServiceApplication.class, args);
    }
}
