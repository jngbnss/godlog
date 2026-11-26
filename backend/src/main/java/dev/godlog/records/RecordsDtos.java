package dev.godlog.records;

import java.time.LocalDate;
import java.util.List;

public final class RecordsDtos {

	private RecordsDtos() {
	}

	public record ProblemDto(Long id, int bojId, String title, String level, List<String> tags,
			Integer reviewIntervalDays, LocalDate nextReviewDate, Attempt.Result lastResult,
			LocalDate lastAttemptDate) {

		static ProblemDto of(Problem p, Attempt last) {
			return new ProblemDto(p.getId(), p.getBojId(), p.getTitle(), p.getLevel(),
					p.getTags().stream().sorted().toList(), p.getReviewIntervalDays(), p.getNextReviewDate(),
					last == null ? null : last.getResult(), last == null ? null : last.getDate());
		}
	}

	public record AttemptDto(Long id, LocalDate date, Integer minutes, Attempt.Result result, String memo) {

		static AttemptDto of(Attempt a) {
			return new AttemptDto(a.getId(), a.getDate(), a.getMinutes(), a.getResult(), a.getMemo());
		}
	}

	public record ProblemView(ProblemDto problem, List<AttemptDto> attempts) {
	}

	public record TagStat(String tag, long total, long self, long hint, long editorial, long fail) {
	}

	public record CsQuestionDto(Long id, CsQuestion.Field field, Long parentId, String question,
			CsQuestion.Importance importance, int understanding, Integer reviewIntervalDays,
			LocalDate nextReviewDate, String note) {

		static CsQuestionDto of(CsQuestion q) {
			return new CsQuestionDto(q.getId(), q.getField(), q.getParentId(), q.getQuestion(), q.getImportance(),
					q.getUnderstanding(), q.getReviewIntervalDays(), q.getNextReviewDate(), q.getNote());
		}
	}

	public record CsReviewDto(Long id, LocalDate date, CsReview.Result result, String memo) {

		static CsReviewDto of(CsReview r) {
			return new CsReviewDto(r.getId(), r.getDate(), r.getResult(), r.getMemo());
		}
	}

	public record CsQuestionView(CsQuestionDto question, List<CsReviewDto> reviews) {
	}

	/** 오늘 화면의 복습 예정 항목 */
	public record DueProblem(Long id, int bojId, String title, LocalDate nextReviewDate) {
	}

	public record DueQuestion(Long id, CsQuestion.Field field, String question, LocalDate nextReviewDate) {
	}
}
