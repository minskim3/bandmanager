package com.bandmanager;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	public static final String RECORDING_BUCKET = "recordings";

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse("postgres:17"));
	}

	/** NFR-4: S3 대신 쓰는 S3 호환 서버. 버킷은 시작할 때 만든다 */
	@Bean
	GenericContainer<?> s3Container() {
		return new GenericContainer<>(DockerImageName.parse("adobe/s3mock:5.2.3")).withExposedPorts(9090)
			.withEnv("COM_ADOBE_TESTING_S3MOCK_STORE_INITIAL_BUCKETS", RECORDING_BUCKET);
	}

	@Bean
	DynamicPropertyRegistrar s3Properties(GenericContainer<?> s3Container) {
		return registry -> {
			registry.add("storage.endpoint",
					() -> "http://" + s3Container.getHost() + ":" + s3Container.getMappedPort(9090));
			registry.add("storage.bucket", () -> RECORDING_BUCKET);
			registry.add("storage.access-key", () -> "test");
			registry.add("storage.secret-key", () -> "test");
		};
	}

}
