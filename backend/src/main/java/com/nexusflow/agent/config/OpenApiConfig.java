package com.nexusflow.agent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI nexusFlowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("NexusFlow Agent Platform API")
                        .version("1.0.0")
                        .description("企业级多模型智能体编排平台 REST & SSE 接口文档：涵盖 Agent 任务规划流式执行、多轮会话、PostgreSQL + pgvector RAG 知识库、Tool Calling 注册中心与多模型动态路由。")
                        .contact(new Contact()
                                .name("fengdaoquan30")
                                .url("https://github.com/fengdaoquan30/nexusflow-agent"))
                        .license(new License().name("MIT")));
    }
}
