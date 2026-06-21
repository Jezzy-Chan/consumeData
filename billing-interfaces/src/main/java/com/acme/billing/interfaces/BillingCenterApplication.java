package com.acme.billing.interfaces;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 计费账单中台启动类。
 */
@MapperScan("com.acme.billing.infrastructure.persistence.mapper")
@SpringBootApplication(scanBasePackages = "com.acme.billing")
public class BillingCenterApplication {

    public static void main(String[] args) {
        SpringApplication.run(BillingCenterApplication.class, args);
    }
}
