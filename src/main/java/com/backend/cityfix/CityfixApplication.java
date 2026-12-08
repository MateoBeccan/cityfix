package com.backend.cityfix;

import com.backend.cityfix.demo.DemoMigration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CityfixApplication {

	public static void main(String[] args) {
		if (args.length == 1 && "--migrate-demo".equals(args[0])) {
			DemoMigration.run();
			return;
		}
		SpringApplication.run(CityfixApplication.class, args);
	}
}
