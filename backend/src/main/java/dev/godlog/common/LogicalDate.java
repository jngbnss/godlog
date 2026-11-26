package dev.godlog.common;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * 논리 날짜의 유일한 소유자. 하루는 Asia/Seoul 04:00에 바뀐다.
 * 서버 시간대와 무관하게 같은 결과를 내야 하므로 Instant에서만 계산한다.
 */
@Component
public class LogicalDate {

	public static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
	public static final int CUTOFF_HOUR = 4;

	private final Clock clock;

	public LogicalDate(Clock clock) {
		this.clock = clock;
	}

	public static LocalDate of(Instant instant) {
		return instant.atZone(ZONE).minusHours(CUTOFF_HOUR).toLocalDate();
	}

	public static LocalDate weekStartOf(LocalDate date) {
		return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	}

	public LocalDate today() {
		return of(clock.instant());
	}

	public LocalDate thisWeek() {
		return weekStartOf(today());
	}

	public Instant now() {
		return clock.instant();
	}

	public void requireNotFuture(LocalDate date) {
		if (date.isAfter(today())) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "FUTURE_DATE", "미래 날짜에는 기록할 수 없어요");
		}
	}
}
