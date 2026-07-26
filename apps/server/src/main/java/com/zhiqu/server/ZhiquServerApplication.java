package com.zhiqu.server;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class ZhiquServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(ZhiquServerApplication.class, args);
	}

}
