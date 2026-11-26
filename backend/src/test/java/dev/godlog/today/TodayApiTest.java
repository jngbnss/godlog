package dev.godlog.today;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import dev.godlog.support.ApiTest;

class TodayApiTest extends ApiTest {

	private static final String CLIENT_ID = "6f1c2a52-0000-4000-8000-000000000001";

	@Test
	void 새벽_3시에는_어제_화면을_보여준다() throws Exception {
		clock.setKst(LocalDateTime.of(2026, 12, 3, 3, 0));

		get("/api/today").andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-12-02"))
				.andExpect(jsonPath("$.logicalToday").value("2026-12-02"))
				.andExpect(jsonPath("$.weekStart").value("2026-11-30"));
	}

	@Test
	void 미래_날짜는_볼_수_없다() throws Exception {
		get("/api/today?date=2026-12-03").andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("FUTURE_DATE"));
	}

	@Test
	void 같은_clientId로_다시_보내면_기록은_하나다() throws Exception {
		long goal = insertGoal("유산소", "MINUTES", 150);
		String body = """
				{"clientId":"%s","date":"2026-12-02","goalId":%d,"text":"러닝","minutes":30}
				""".formatted(CLIENT_ID, goal);

		post("/api/logs", body).andExpect(status().isCreated());
		post("/api/logs", body).andExpect(status().isOk()).andExpect(jsonPath("$.minutes").value(30));

		assertThat(jdbc.queryForObject("SELECT count(*) FROM log", Long.class)).isEqualTo(1);
	}

	@Test
	void 목표_단위에_맞지_않는_값은_거절한다() throws Exception {
		long minutesGoal = insertGoal("유산소", "MINUTES", 150);
		long daysGoal = insertGoal("식단 기록", "DAYS", 5);

		post("/api/logs", """
				{"clientId":"%s","date":"2026-12-02","goalId":%d,"count":2}
				""".formatted(CLIENT_ID, minutesGoal)).andExpect(status().isBadRequest());
		post("/api/logs", """
				{"clientId":"%s","date":"2026-12-02","goalId":%d,"minutes":10}
				""".formatted(CLIENT_ID, daysGoal)).andExpect(status().isBadRequest());
		post("/api/logs", """
				{"clientId":"%s","date":"2026-12-02","goalId":%d,"text":"샐러드"}
				""".formatted(CLIENT_ID, daysGoal)).andExpect(status().isCreated());
	}

	@Test
	void 보관한_목표에는_기록할_수_없다() throws Exception {
		long goal = insertGoal("유산소", "MINUTES", 150);
		jdbc.update("UPDATE goal SET archived = true WHERE id = ?", goal);

		post("/api/logs", """
				{"clientId":"%s","date":"2026-12-02","goalId":%d,"minutes":30}
				""".formatted(CLIENT_ID, goal)).andExpect(status().isBadRequest());
	}

	@Test
	void 미래_날짜로는_기록할_수_없다() throws Exception {
		post("/api/logs", """
				{"clientId":"%s","date":"2026-12-03","text":"내일"}
				""".formatted(CLIENT_ID)).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("FUTURE_DATE"));
	}

	@Test
	void 체크인은_보낸_값으로_통째로_바뀐다() throws Exception {
		put("/api/check-ins/2026-12-02", """
				{"condition":"BAD","weightKg":85.4}
				""").andExpect(status().isOk());
		put("/api/check-ins/2026-12-02", """
				{"weightKg":85.2}
				""").andExpect(status().isOk());

		get("/api/today").andExpect(jsonPath("$.checkIn.condition").value(nullValue()))
				.andExpect(jsonPath("$.checkIn.weightKg").value(85.2));
	}

	@Test
	void 오늘_할_일은_날짜_지정과_주간_미지정을_함께_보여준다() throws Exception {
		long primary = insertGoal("백준", "COUNT", 10);
		jdbc.update("INSERT INTO goal(area, tier, title, metric_type) VALUES ('ENGLISH','RECOMMENDED','영어','DAYS')");
		// 이번 주(11/30~), 오늘은 12/2
		jdbc.update("INSERT INTO task(title, kind, week_start, goal_id) VALUES ('영어 미드','PLAN','2026-11-30',2)");
		jdbc.update("INSERT INTO task(title, kind, week_start, goal_id) VALUES ('백준 2문제','PLAN','2026-11-30',?)", primary);
		jdbc.update("INSERT INTO task(title, kind, week_start, date) VALUES ('오늘 지정','PLAN','2026-11-30','2026-12-02')");
		jdbc.update("INSERT INTO task(title, kind, week_start, date) VALUES ('내일 지정','PLAN','2026-11-30','2026-12-03')");
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('지난주','PLAN','2026-11-23')");
		jdbc.update("INSERT INTO task(title, kind, week_start, status) VALUES ('버림','PLAN','2026-11-30','DROPPED')");
		// 어제 끝낸 날짜 없는 계획은 오늘 목록에 없어야 한다.
		jdbc.update("INSERT INTO task(title, kind, week_start, status, completed_at) "
				+ "VALUES ('어제 끝냄','PLAN','2026-11-30','DONE','2026-12-01T03:00:00Z')");

		get("/api/today").andExpect(jsonPath("$.tasks[*].title").value(contains("백준 2문제", "영어 미드", "오늘 지정")));
	}

	@Test
	void 지난_날짜를_열면_그_날짜_기준으로_보여준다() throws Exception {
		jdbc.update("INSERT INTO task(title, kind, week_start, date) VALUES ('지난주 금','PLAN','2026-11-23','2026-11-27')");
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('이번주','PLAN','2026-11-30')");

		get("/api/today?date=2026-11-27").andExpect(jsonPath("$.weekStart").value("2026-11-23"))
				.andExpect(jsonPath("$.tasks", hasSize(1))).andExpect(jsonPath("$.tasks[0].title").value("지난주 금"));
	}

	@Test
	void 기록을_지우면_목록에서_사라진다() throws Exception {
		long id = idOf(post("/api/logs", """
				{"clientId":"%s","date":"2026-12-02","text":"메모"}
				""".formatted(CLIENT_ID)));

		delete("/api/logs/{id}", id).andExpect(status().isNoContent());
		get("/api/today").andExpect(jsonPath("$.logs", hasSize(0)));
	}
}
