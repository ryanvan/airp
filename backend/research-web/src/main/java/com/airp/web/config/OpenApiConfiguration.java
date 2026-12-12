package com.airp.web.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    public OpenAPI airpOpenApi() {
        return new OpenAPI().info(new Info()
                .title("AIRP")
                .version("0.1.0")
                .description("研究项目与研究任务接口。展开接口后点 Try it out 即可调用，成功时响应 code 为 0。"));
    }
}
