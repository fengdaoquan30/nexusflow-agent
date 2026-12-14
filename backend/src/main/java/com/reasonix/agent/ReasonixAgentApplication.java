package com.reasonix.agent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.reasonix.agent.mapper")
public class ReasonixAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReasonixAgentApplication.class, args);
    }
}
