package com.zhiqu.server;

import com.zhiqu.server.config.JailbreakDeepSeekProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
@EnableConfigurationProperties(JailbreakDeepSeekProperties.class)
public class ZhiquServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(ZhiquServerApplication.class, args);
	}

}
