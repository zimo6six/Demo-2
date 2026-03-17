package com.bank.service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 银行服务启动类 — 故障注入版本
 *
 * ⚠️  此版本含 3 个故意注入的 Bug，供 Demo 3 /self-heal 演示使用
 *
 * Bug 1: application.yml maximum-pool-size=1  → 503 连接超时
 * Bug 2: TransferService.java Optional.get()   → 500 空指针
 * Bug 3: TransactionLogger.java ArrayList 无限增长 → OOM
 */
@SpringBootApplication
public class BankServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(BankServiceApplication.class, args);
    }
}
