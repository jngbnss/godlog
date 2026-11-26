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
public class CsReview {

	public enum Result {
		GOOD(Outcome.SUCCESS), PARTIAL(Outcome.PARTIAL), FAIL(Outcome.FAIL);

		final Outcome outcome;

		Result(Outcome outcome) {
			this.outcome = outcome;
		}
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	Long questionId;

	LocalDate date;

	@Enumerated(EnumType.STRING)
	Result result;

	String memo;

	protected CsReview() {
	}

	CsReview(Long questionId, LocalDate date, Result result, String memo) {
		this.questionId = questionId;
		this.date = date;
		this.result = result;
		this.memo = memo;
	}

	public Long getId() {
		return id;
	}

	public Long getQuestionId() {
		return questionId;
	}

	public LocalDate getDate() {
		return date;
	}

	public Result getResult() {
		return result;
	}

	public String getMemo() {
		return memo;
	}
}
