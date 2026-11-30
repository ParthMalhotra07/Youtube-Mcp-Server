package com.YoutubeMcp.YoutubeMcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(WorkflowLimits.class)
public class YoutubeMcpApplication {

	public static void main(String[] args) {
		SpringApplication.run(YoutubeMcpApplication.class, args);
	}

}
