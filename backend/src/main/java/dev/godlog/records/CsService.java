package dev.godlog.records;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.godlog.common.ApiException;
import dev.godlog.common.LogicalDate;
import dev.godlog.common.ReviewSchedule;
import dev.godlog.records.RecordsDtos.CsQuestionDto;
import dev.godlog.records.RecordsDtos.CsQuestionView;
import dev.godlog.records.RecordsDtos.CsReviewDto;
import dev.godlog.records.RecordsDtos.DueQuestion;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
@Transactional
public class CsService {

	public record CreateRequest(@NotNull CsQuestion.Field field, Long parentId,
			@NotBlank @Size(max = 300) String question, @NotNull CsQuestion.Importance importance,
			@Min(1) @Max(3) Integer understanding) {
	}

	/** parentId는 받지 않는다. 생성 후에는 위치를 바꿀 수 없다. */
	public record PatchRequest(@Size(min = 1, max = 300) String question, CsQuestion.Importance importance,
			@Min(1) @Max(3) Integer understanding, @Size(max = 20000) String note) {
	}

	public record ReviewRequest(@NotNull LocalDate date, @NotNull CsReview.Result result,
			@Size(max = 1000) String memo) {
	}

	private final CsQuestionRepository questions;
	private final CsReviewRepository reviews;
	private final LogicalDate logicalDate;

	CsService(CsQuestionRepository questions, CsReviewRepository reviews, LogicalDate logicalDate) {
		this.questions = questions;
		this.reviews = reviews;
		this.logicalDate = logicalDate;
	}

	@Transactional(readOnly = true)
	public List<CsQuestionDto> list(CsQuestion.Field field) {
		List<CsQuestion> found = field == null ? questions.findAll(org.springframework.data.domain.Sort.by("id"))
				: questions.findByFieldOrderByIdAsc(field);
		return found.stream().map(CsQuestionDto::of).toList();
	}

	@Transactional(readOnly = true)
	public CsQuestionView view(long id) {
		CsQuestion question = questions.findById(id).orElseThrow(ApiException::notFound);
		return new CsQuestionView(CsQuestionDto.of(question),
				reviews.findByQuestionIdOrderByDateDescIdDesc(id).stream().map(CsReviewDto::of).toList());
	}

	public CsQuestionDto create(CreateRequest req) {
		if (req.parentId() != null) {
			CsQuestion parent = questions.findById(req.parentId())
					.orElseThrow(() -> ApiException.validation("없는 상위 질문이에요"));
			if (parent.getField() != req.field()) {
				throw ApiException.validation("꼬리질문은 상위 질문과 같은 분야여야 해요");
			}
		}
		CsQuestion question = new CsQuestion(req.field(), req.parentId(), req.question().strip(), req.importance(),
				req.understanding() == null ? 1 : req.understanding());
		return CsQuestionDto.of(questions.saveAndFlush(question));
	}

	public CsQuestionDto patch(long id, PatchRequest req) {
		CsQuestion question = questions.findById(id).orElseThrow(ApiException::notFound);
		if (req.question() != null) {
			question.question = req.question().strip();
		}
		if (req.importance() != null) {
			question.importance = req.importance();
		}
		if (req.understanding() != null) {
			question.understanding = req.understanding();
		}
		if (req.note() != null) {
			question.note = req.note();
		}
		return CsQuestionDto.of(questions.saveAndFlush(question));
	}

	public CsReviewDto addReview(long questionId, ReviewRequest req) {
		CsQuestion question = questions.findById(questionId).orElseThrow(ApiException::notFound);
		logicalDate.requireNotFuture(req.date());
		CsReview review = reviews
				.save(new CsReview(questionId, req.date(), req.result(), ProblemService.blankToNull(req.memo())));
		if (!reviews.existsByQuestionIdAndDateAfter(questionId, req.date())) {
			int interval = ReviewSchedule.next(question.reviewIntervalDays, req.result().outcome);
			question.reviewIntervalDays = interval;
			question.nextReviewDate = req.date().plusDays(interval);
		}
		return CsReviewDto.of(review);
	}

	@Transactional(readOnly = true)
	public List<DueQuestion> due(LocalDate date) {
		return questions.findTop3ByNextReviewDateLessThanEqualOrderByNextReviewDateAscIdAsc(date).stream()
				.map(q -> new DueQuestion(q.getId(), q.getField(), q.getQuestion(), q.getNextReviewDate())).toList();
	}
}
