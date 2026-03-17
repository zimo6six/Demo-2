package com.bank.transfer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 银行转账系统 Spring Boot 启动类
 *
 * ⚠️  本应用为 Claude Code Demo 2「代码安全审计」教学用途
 *     代码中故意植入了 8 个安全漏洞，请勿用于生产环境！
 */
@SpringBootApplication
public class BankTransferApplication {

    public static void main(String[] args) {
        SpringApplication.run(BankTransferApplication.class, args);
    }
}
