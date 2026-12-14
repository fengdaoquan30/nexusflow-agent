package com.nexusflow.agent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.nexusflow.agent.mapper")
public class NexusFlowAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(NexusFlowAgentApplication.class, args);
    }
}
