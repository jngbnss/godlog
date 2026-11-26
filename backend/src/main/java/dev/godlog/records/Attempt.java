package dev.godlog.records;

import java.time.LocalDate;

import dev.godlog.common.ReviewSchedule.Outcome;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Attempt {

	public enum Result {
		SELF(Outcome.SUCCESS), HINT(Outcome.PARTIAL), EDITORIAL(Outcome.FAIL), FAIL(Outcome.FAIL);

		final Outcome outcome;

		Result(Outcome outcome) {
			this.outcome = outcome;
		}
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	Long problemId;

	LocalDate date;

	Integer minutes;

	@Enumerated(EnumType.STRING)
	Result result;

	String memo;

	protected Attempt() {
	}

	Attempt(Long problemId, LocalDate date, Integer minutes, Result result, String memo) {
		this.problemId = problemId;
		this.date = date;
		this.minutes = minutes;
		this.result = result;
		this.memo = memo;
	}

	public Long getId() {
		return id;
	}

	public Long getProblemId() {
		return problemId;
	}

	public LocalDate getDate() {
		return date;
	}

	public Integer getMinutes() {
		return minutes;
	}

	public Result getResult() {
		return result;
	}

	public String getMemo() {
		return memo;
	}
}
