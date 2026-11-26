package dev.godlog.records;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import dev.godlog.support.ApiTest;

class RecordsApiTest extends ApiTest {

	@Test
	void 같은_백준_번호는_합쳐지고_태그는_소문자가_된다() throws Exception {
		post("/api/problems", """
				{"bojId":14503,"title":"로봇 청소기","tags":[" Implementation ","Simulation"]}
				""").andExpect(status().isCreated());
		post("/api/problems", """
				{"bojId":14503,"tags":["simulation","graph"]}
				""").andExpect(status().isOk()).andExpect(jsonPath("$.title").value("로봇 청소기"))
				.andExpect(jsonPath("$.tags").value(contains("graph", "implementation", "simulation")));
	}

	@Test
	void 시도를_기록하면_복습일이_정해진다() throws Exception {
		long id = idOf(post("/api/problems", """
				{"bojId":14503}
				"""));

		post("/api/problems/{id}/attempts", """
				{"date":"2026-11-25","result":"SELF","minutes":40}
				""", id).andExpect(status().isCreated());
		get("/api/problems/{id}", id).andExpect(jsonPath("$.problem.nextReviewDate").value("2026-12-02"))
				.andExpect(jsonPath("$.problem.reviewIntervalDays").value(7));

		// 오늘(12/2) 화면의 복습 예정에 나온다.
		get("/api/today").andExpect(jsonPath("$.dueProblems[0].bojId").value(14503));

		post("/api/problems/{id}/attempts", """
				{"date":"2026-12-02","result":"SELF"}
				""", id);
		get("/api/problems/{id}", id).andExpect(jsonPath("$.problem.nextReviewDate").value("2026-12-16"))
				.andExpect(jsonPath("$.problem.lastResult").value("SELF"));
	}

	@Test
	void 지난_날짜를_채워_넣어도_최신_복습_일정은_그대로다() throws Exception {
		long id = idOf(post("/api/problems", """
				{"bojId":1000}
				"""));
		post("/api/problems/{id}/attempts", """
				{"date":"2026-12-01","result":"SELF"}
				""", id);
		post("/api/problems/{id}/attempts", """
				{"date":"2026-11-20","result":"FAIL"}
				""", id);

		get("/api/problems/{id}", id).andExpect(jsonPath("$.problem.nextReviewDate").value("2026-12-08"))
				.andExpect(jsonPath("$.attempts", hasSize(2)));
	}

	@Test
	void 태그별_결과를_센다() throws Exception {
		long a = idOf(post("/api/problems", """
				{"bojId":1,"tags":["dp"]}
				"""));
		long b = idOf(post("/api/problems", """
				{"bojId":2,"tags":["dp","greedy"]}
				"""));
		post("/api/problems/{id}/attempts", """
				{"date":"2026-12-01","result":"SELF"}
				""", a);
		post("/api/problems/{id}/attempts", """
				{"date":"2026-12-01","result":"HINT"}
				""", b);

		get("/api/problems/stats/tags").andExpect(jsonPath("$[0].tag").value("dp"))
				.andExpect(jsonPath("$[0].total").value(2)).andExpect(jsonPath("$[0].self").value(1))
				.andExpect(jsonPath("$[0].hint").value(1)).andExpect(jsonPath("$[1].tag").value("greedy"));
	}

	@Test
	void CS_꼬리질문은_같은_분야여야_한다() throws Exception {
		long root = idOf(post("/api/cs-questions", """
				{"field":"NETWORK","question":"TCP와 UDP의 차이는?","importance":"S"}
				"""));

		post("/api/cs-questions", """
				{"field":"NETWORK","parentId":%d,"question":"3-way handshake는 왜 3번인가?","importance":"A"}
				""".formatted(root)).andExpect(status().isCreated()).andExpect(jsonPath("$.parentId").value(root));
		post("/api/cs-questions", """
				{"field":"OS","parentId":%d,"question":"다른 분야","importance":"B"}
				""".formatted(root)).andExpect(status().isBadRequest());
	}

	@Test
	void CS_복습에_실패하면_다음날_다시_본다() throws Exception {
		long id = idOf(post("/api/cs-questions", """
				{"field":"DATABASE","question":"인덱스는 왜 B+Tree인가?","importance":"S"}
				"""));

		post("/api/cs-questions/{id}/reviews", """
				{"date":"2026-12-02","result":"FAIL","memo":"리프 연결 설명 못 함"}
				""", id).andExpect(status().isCreated());

		get("/api/cs-questions/{id}", id).andExpect(jsonPath("$.question.nextReviewDate").value("2026-12-03"))
				.andExpect(jsonPath("$.reviews[0].memo").value("리프 연결 설명 못 함"));
	}

	@Test
	void 미래_날짜의_시도는_거절한다() throws Exception {
		long id = idOf(post("/api/problems", """
				{"bojId":1000}
				"""));
		post("/api/problems/{id}/attempts", """
				{"date":"2026-12-03","result":"SELF"}
				""", id).andExpect(status().isBadRequest());
	}
}
