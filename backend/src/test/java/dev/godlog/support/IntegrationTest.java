package dev.godlog.support;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

import dev.godlog.TestcontainersConfiguration;

/** 실제 Postgres(Testcontainers)에 붙는 테스트의 공통 바탕. 매 테스트 전에 데이터를 비운다. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

	@Autowired
	protected JdbcTemplate jdbc;

	@Autowired
	protected MutableClock clock;

	@BeforeEach
	void resetState() {
		jdbc.execute("TRUNCATE goal, task, log, check_in, problem, problem_tag, attempt, cs_question, cs_review "
				+ "RESTART IDENTITY CASCADE");
		clock.setKst(LocalDateTime.of(2026, 12, 2, 12, 0));
	}

	protected long insertGoal(String title, String metricType, Integer weeklyTarget) {
		return jdbc.queryForObject(
				"INSERT INTO goal(area, tier, title, metric_type, weekly_target) VALUES ('HEALTH','PRIMARY',?,?,?) RETURNING id",
				Long.class, title, metricType, weeklyTarget);
	}
}
