package dev.godlog;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import dev.godlog.support.MutableClock;

@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

	// 컨테이너는 테스트 JVM 전체에서 하나만 띄운다.
	private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:16"))
			// Windows Docker Desktop에서 로그 스트림 대기가 타임아웃되어 포트 대기로 바꾼다.
			.waitingFor(Wait.forListeningPort());

	static {
		POSTGRES.start();
	}

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return POSTGRES;
	}

	@Bean
	@Primary
	MutableClock testClock() {
		return new MutableClock();
	}
}
