package dev.godlog.common;

/** 복습 간격 규칙. 알고리즘 문제와 CS 질문이 함께 쓴다. */
public final class ReviewSchedule {

	public enum Outcome { SUCCESS, PARTIAL, FAIL }

	public static final int MIN_SUCCESS_DAYS = 7;
	public static final int MAX_DAYS = 120;

	private ReviewSchedule() {
	}

	public static int next(Integer prevIntervalDays, Outcome outcome) {
		return switch (outcome) {
			case SUCCESS -> Math.min(MAX_DAYS, Math.max(MIN_SUCCESS_DAYS, (prevIntervalDays == null ? 0 : prevIntervalDays) * 2));
			case PARTIAL -> 3;
			case FAIL -> 1;
		};
	}
}
