package com.climbtraining;

import org.springframework.boot.SpringApplication;

public class TestClimbTrainingApplication {

	public static void main(String[] args) {
		SpringApplication.from(ClimbTrainingApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
