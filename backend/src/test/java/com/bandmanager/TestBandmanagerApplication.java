package com.bandmanager;

import org.springframework.boot.SpringApplication;

public class TestBandmanagerApplication {

	public static void main(String[] args) {
		SpringApplication.from(BandmanagerApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
