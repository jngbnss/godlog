package dev.godlog.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.godlog.common.ReviewSchedule.Outcome;

class ReviewScheduleTest {

	@ParameterizedTest(name = "이전 간격 {0}, {1} -> {2}일")
	@CsvSource(nullValues = "null", value = {
			"null, SUCCESS, 7",   // 첫 성공은 7일
			"1,    SUCCESS, 7",   // 실패 직후 성공해도 최소 7일
			"7,    SUCCESS, 14",  // 성공하면 2배
			"14,   SUCCESS, 28",
			"100,  SUCCESS, 120", // 상한 120일
			"28,   PARTIAL, 3",   // 힌트를 봤으면 3일
			"null, PARTIAL, 3",
			"28,   FAIL,    1",   // 실패하면 1일로 리셋
			"null, FAIL,    1" })
	void 다음_복습_간격(Integer prev, Outcome outcome, int expected) {
		assertThat(ReviewSchedule.next(prev, outcome)).isEqualTo(expected);
	}
}
