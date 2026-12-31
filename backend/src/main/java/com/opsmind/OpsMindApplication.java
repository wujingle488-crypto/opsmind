package com.opsmind;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * OpsMind 智能 IT 运维工单管理系统 启动类
 */
@SpringBootApplication
@MapperScan({
        "com.opsmind.auth.mapper",
        "com.opsmind.ticket.mapper",
        "com.opsmind.knowledge.mapper",
        "com.opsmind.ai.mapper"
})
public class OpsMindApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpsMindApplication.class, args);
    }
}
