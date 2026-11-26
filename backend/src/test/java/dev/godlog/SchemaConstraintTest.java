package dev.godlog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import dev.godlog.support.IntegrationTest;

/** 앱 코드가 틀려도 DB가 마지막으로 막아 주는 규칙들. */
class SchemaConstraintTest extends IntegrationTest {

	@Test
	void 계획은_월요일_주에만_속한다() {
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('ok','PLAN','2026-11-30')");

		assertThatThrownBy(() -> jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('x','PLAN','2026-12-01')"))
				.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("task_week_mon");
	}

	@Test
	void 지정_날짜는_그_주_안이어야_한다() {
		assertThatThrownBy(() -> jdbc
				.update("INSERT INTO task(title, kind, week_start, date) VALUES ('x','PLAN','2026-11-30','2026-12-07')"))
				.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("task_date_in_wk");
	}

	@Test
	void 잡무는_주에_묶이지_않는다() {
		assertThatThrownBy(() -> jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('x','CHORE','2026-11-30')"))
				.isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("task_plan_week");
	}

	@Test
	void 같은_할_일은_한_번만_이월된다() {
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('원본','PLAN','2026-11-23')");
		jdbc.update("INSERT INTO task(title, kind, week_start, carried_from_id) VALUES ('이월','PLAN','2026-11-30',1)");

		assertThatThrownBy(() -> jdbc
				.update("INSERT INTO task(title, kind, week_start, carried_from_id) VALUES ('중복','PLAN','2026-11-30',1)"))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM task WHERE carried_from_id = 1", Long.class)).isEqualTo(1);
	}

	@Test
	void 같은_clientId의_기록은_하나만_남는다() {
		String sql = "INSERT INTO log(client_id, date, text) VALUES ('11111111-1111-1111-1111-111111111111','2026-12-02','a')";
		jdbc.update(sql);

		assertThatThrownBy(() -> jdbc.update(sql)).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void 태그는_소문자로만_저장된다() {
		jdbc.update("INSERT INTO problem(boj_id) VALUES (1000)");

		assertThatThrownBy(() -> jdbc.update("INSERT INTO problem_tag VALUES (1,'DP')"))
				.isInstanceOf(DataIntegrityViolationException.class);
	}
}
