package dev.godlog.support;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import dev.godlog.common.LogicalDate;

/** 테스트에서 "지금"을 바꿀 수 있는 Clock. 기본값은 2026-12-02(수) 12:00 KST. */
public class MutableClock extends Clock {

	private Instant instant;

	public MutableClock() {
		setKst(LocalDateTime.of(2026, 12, 2, 12, 0));
	}

	public void setKst(LocalDateTime kst) {
		this.instant = kst.atZone(LogicalDate.ZONE).toInstant();
	}

	@Override
	public ZoneId getZone() {
		return ZoneOffset.UTC;
	}

	@Override
	public Clock withZone(ZoneId zone) {
		return this;
	}

	@Override
	public Instant instant() {
		return instant;
	}
}
