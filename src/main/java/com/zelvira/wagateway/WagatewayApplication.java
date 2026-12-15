package com.zelvira.wagateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class WagatewayApplication {

	public static void main(String[] args) {
		SpringApplication.run(WagatewayApplication.class, args);
	}

}
