package dev.godlog.week;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import dev.godlog.support.ApiTest;

class WeekApiTest extends ApiTest {

	@Test
	void 주간_진행률은_기록으로만_계산하고_기록이_없으면_null이다() throws Exception {
		long run = insertGoal("유산소", "MINUTES", 150);
		long diet = insertGoal("식단", "DAYS", 5);
		long empty = insertGoal("웨이트", "COUNT", 4);
		jdbc.update("INSERT INTO log(client_id, date, goal_id, minutes) VALUES (gen_random_uuid(),'2026-11-30',?,100)", run);
		jdbc.update("INSERT INTO log(client_id, date, goal_id, minutes) VALUES (gen_random_uuid(),'2026-12-01',?,80)", run);
		jdbc.update("INSERT INTO log(client_id, date, goal_id, minutes) VALUES (gen_random_uuid(),'2026-11-29',?,999)", run); // 지난주
		jdbc.update("INSERT INTO log(client_id, date, goal_id) VALUES (gen_random_uuid(),'2026-12-01',?)", diet);
		jdbc.update("INSERT INTO log(client_id, date, goal_id) VALUES (gen_random_uuid(),'2026-12-01',?)", diet); // 같은 날 두 번
		jdbc.update("INSERT INTO log(client_id, date, minutes) VALUES (gen_random_uuid(),'2026-12-01',60)"); // 목표 없음
		// 계획을 끝내도 기록이 없으면 진행률에 들어가지 않는다.
		jdbc.update("INSERT INTO task(title, kind, week_start, goal_id, status, completed_at) "
				+ "VALUES ('웨이트','PLAN','2026-11-30',?,'DONE',now())", empty);

		get("/api/weeks/2026-11-30").andExpect(status().isOk())
				.andExpect(jsonPath("$.progress[?(@.goalId==%d)].actual".formatted(run)).value(180))
				.andExpect(jsonPath("$.progress[?(@.goalId==%d)].ratio".formatted(run)).value(1.2))
				.andExpect(jsonPath("$.progress[?(@.goalId==%d)].actual".formatted(diet)).value(1))
				.andExpect(jsonPath("$.progress[?(@.goalId==%d)].actual".formatted(empty)).value(contains((Object) null)));
	}

	private static org.hamcrest.Matcher<Iterable<? extends Object>> contains(Object item) {
		return org.hamcrest.Matchers.contains(item);
	}

	@Test
	void 월요일이_아닌_주는_거절한다() throws Exception {
		get("/api/weeks/2026-12-01").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("NOT_MONDAY"));
	}

	@Test
	void 날짜를_정한_할_일은_그_주에_들어간다() throws Exception {
		post("/api/tasks", """
				{"kind":"PLAN","title":"러닝","date":"2026-12-04","weekStart":"2026-11-23"}
				""").andExpect(status().isCreated()).andExpect(jsonPath("$.weekStart").value("2026-11-30"));
		post("/api/tasks", """
				{"kind":"PLAN","title":"주간"}
				""").andExpect(status().isCreated()).andExpect(jsonPath("$.weekStart").value("2026-11-30"));
	}

	@Test
	void 이월은_한_번만_된다() throws Exception {
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('포트폴리오 초안','PLAN','2026-11-23')");

		post("/api/tasks/1/carry", null).andExpect(status().isCreated())
				.andExpect(jsonPath("$.weekStart").value("2026-11-30")).andExpect(jsonPath("$.carriedFromId").value(1));
		post("/api/tasks/1/carry", null).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ALREADY_CARRIED"));

		assertThat(jdbc.queryForObject("SELECT status FROM task WHERE id = 1", String.class)).isEqualTo("DROPPED");
		assertThat(jdbc.queryForObject("SELECT count(*) FROM task WHERE kind='PLAN'", Long.class)).isEqualTo(2);
	}

	@Test
	void 밀린_할_일은_주별로_묶이고_한번에_버릴_수_있다() throws Exception {
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('a','PLAN','2026-11-16')");
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('b','PLAN','2026-11-23')");
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('c','PLAN','2026-11-23')");
		jdbc.update("INSERT INTO task(title, kind, week_start) VALUES ('이번주','PLAN','2026-11-30')");

		get("/api/tasks/backlog").andExpect(jsonPath("$.weeks", hasSize(2)))
				.andExpect(jsonPath("$.weeks[0].weekStart").value("2026-11-23"))
				.andExpect(jsonPath("$.weeks[0].tasks", hasSize(2)));
		get("/api/weeks/2026-11-30").andExpect(jsonPath("$.backlogCount").value(3));

		post("/api/tasks/drop", """
				{"ids":[1,2,3]}
				""").andExpect(status().isNoContent());
		get("/api/tasks/backlog").andExpect(jsonPath("$.weeks", hasSize(0)));
	}

	@Test
	void 오래된_버전으로_수정하면_409다() throws Exception {
		long id = idOf(post("/api/tasks", """
				{"kind":"PLAN","title":"러닝"}
				"""));
		patch("/api/tasks/{id}", """
				{"version":0,"status":"DONE"}
				""", id).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));

		patch("/api/tasks/{id}", """
				{"version":0,"title":"다른 기기"}
				""", id).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));
	}

	@Test
	void 버린_할_일은_고칠_수_없다() throws Exception {
		jdbc.update("INSERT INTO task(title, kind, week_start, status) VALUES ('x','PLAN','2026-11-30','DROPPED')");

		patch("/api/tasks/1", """
				{"version":0,"status":"TODO"}
				""").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
	}

	@Test
	void 잡무는_마감_순이고_마감_없는_것은_뒤로_간다() throws Exception {
		post("/api/tasks", """
				{"kind":"CHORE","title":"마감 없음"}
				""").andExpect(status().isCreated()).andExpect(jsonPath("$.weekStart").value(nullValue()));
		post("/api/tasks", """
				{"kind":"CHORE","title":"늦은 마감","dueDate":"2026-12-20"}
				""");
		post("/api/tasks", """
				{"kind":"CHORE","title":"이른 마감","dueDate":"2026-12-05"}
				""");

		get("/api/tasks/chores").andExpect(jsonPath("$[*].title")
				.value(org.hamcrest.Matchers.contains("이른 마감", "늦은 마감", "마감 없음")));
	}

	@Test
	void 기록이_있는_목표는_단위를_바꿀_수_없다() throws Exception {
		long goal = insertGoal("유산소", "MINUTES", 150);
		jdbc.update("INSERT INTO log(client_id, date, goal_id, minutes) VALUES (gen_random_uuid(),'2026-12-01',?,30)", goal);

		patch("/api/goals/{id}", """
				{"version":0,"metricType":"COUNT"}
				""", goal).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("GOAL_METRIC_LOCKED"));
		patch("/api/goals/{id}", """
				{"version":0,"weeklyTarget":120}
				""", goal).andExpect(status().isOk()).andExpect(jsonPath("$.weeklyTarget").value(120));
	}

	@Test
	void 보관한_목표는_목록에서_빠진다() throws Exception {
		long goal = insertGoal("유산소", "MINUTES", 150);
		post("/api/goals/{id}/archive", """
				{"archived":true}
				""", goal).andExpect(status().isOk());

		get("/api/goals").andExpect(jsonPath("$", hasSize(0)));
		get("/api/goals?includeArchived=true").andExpect(jsonPath("$", hasSize(1)));
	}

	@Test
	void 백업_파일이_없으면_백업_기록_없음이다() throws Exception {
		get("/api/weeks/2026-11-30").andExpect(jsonPath("$.backup.lastBackupAt").value(nullValue()));
	}
}
