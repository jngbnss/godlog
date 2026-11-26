package dev.godlog.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.TimeZone;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.godlog.support.MutableClock;

class LogicalDateTest {

	private final TimeZone original = TimeZone.getDefault();

	@AfterEach
	void restoreZone() {
		TimeZone.setDefault(original);
	}

	private static Instant kst(int y, int m, int d, int h, int min) {
		return LocalDateTime.of(y, m, d, h, min).atZone(LogicalDate.ZONE).toInstant();
	}

	@Test
	void 새벽_3시_59분은_전날이다() {
		assertThat(LogicalDate.of(kst(2026, 12, 2, 3, 59))).isEqualTo(LocalDate.of(2026, 12, 1));
	}

	@Test
	void 새벽_4시부터_당일이다() {
		assertThat(LogicalDate.of(kst(2026, 12, 2, 4, 0))).isEqualTo(LocalDate.of(2026, 12, 2));
	}

	@Test
	void 서버_시간대가_달라도_결과가_같다() {
		Instant morning = kst(2026, 12, 2, 8, 30); // UTC로는 아직 12월 1일 23:30

		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
		LocalDate inUtc = LogicalDate.of(morning);
		TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"));
		LocalDate inLa = LogicalDate.of(morning);

		assertThat(inUtc).isEqualTo(LocalDate.of(2026, 12, 2)).isEqualTo(inLa);
	}

	@Test
	void 주는_월요일에_시작한다() {
		assertThat(LogicalDate.weekStartOf(LocalDate.of(2026, 12, 6))).isEqualTo(LocalDate.of(2026, 11, 30)); // 일요일
		assertThat(LogicalDate.weekStartOf(LocalDate.of(2026, 11, 30))).isEqualTo(LocalDate.of(2026, 11, 30)); // 월요일
		assertThat(LogicalDate.weekStartOf(LocalDate.of(2027, 1, 1))).isEqualTo(LocalDate.of(2026, 12, 28)); // 해 넘김
	}

	@Test
	void 월요일_새벽은_아직_지난주다() {
		MutableClock clock = new MutableClock();
		clock.setKst(LocalDateTime.of(2026, 12, 7, 2, 0));

		assertThat(new LogicalDate(clock).thisWeek()).isEqualTo(LocalDate.of(2026, 11, 30));
	}

	@Test
	void 미래_날짜는_거절한다() {
		LogicalDate logicalDate = new LogicalDate(new MutableClock()); // 2026-12-02

		logicalDate.requireNotFuture(LocalDate.of(2026, 12, 2));
		assertThatThrownBy(() -> logicalDate.requireNotFuture(LocalDate.of(2026, 12, 3)))
				.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("FUTURE_DATE"));
	}
}
