package dev.godlog.records;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.godlog.records.RecordsDtos.AttemptDto;
import dev.godlog.records.RecordsDtos.CsQuestionDto;
import dev.godlog.records.RecordsDtos.CsQuestionView;
import dev.godlog.records.RecordsDtos.CsReviewDto;
import dev.godlog.records.RecordsDtos.ProblemDto;
import dev.godlog.records.RecordsDtos.ProblemView;
import dev.godlog.records.RecordsDtos.TagStat;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
class RecordsController {

	private final ProblemService problems;
	private final CsService cs;

	RecordsController(ProblemService problems, CsService cs) {
		this.problems = problems;
		this.cs = cs;
	}

	@GetMapping("/problems")
	List<ProblemDto> problems(@RequestParam(required = false) String tag,
			@RequestParam(defaultValue = "false") boolean due) {
		return problems.list(tag, due);
	}

	@PostMapping("/problems")
	ResponseEntity<ProblemDto> upsertProblem(@Valid @RequestBody ProblemService.UpsertRequest req) {
		ProblemService.Upserted result = problems.upsert(req);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.problem());
	}

	// "stats"가 {id}로 잡히지 않도록 숫자만 받는다.
	@GetMapping("/problems/{id:\\d+}")
	ProblemView problem(@PathVariable long id) {
		return problems.view(id);
	}

	@PatchMapping("/problems/{id:\\d+}")
	ProblemDto patchProblem(@PathVariable long id, @Valid @RequestBody ProblemService.PatchRequest req) {
		return problems.patch(id, req);
	}

	@PostMapping("/problems/{id:\\d+}/attempts")
	@ResponseStatus(HttpStatus.CREATED)
	AttemptDto addAttempt(@PathVariable long id, @Valid @RequestBody ProblemService.AttemptRequest req) {
		return problems.addAttempt(id, req);
	}

	@GetMapping("/problems/stats/tags")
	List<TagStat> tagStats() {
		return problems.tagStats();
	}

	@GetMapping("/cs-questions")
	List<CsQuestionDto> questions(@RequestParam(required = false) CsQuestion.Field field) {
		return cs.list(field);
	}

	@PostMapping("/cs-questions")
	@ResponseStatus(HttpStatus.CREATED)
	CsQuestionDto createQuestion(@Valid @RequestBody CsService.CreateRequest req) {
		return cs.create(req);
	}

	@GetMapping("/cs-questions/{id}")
	CsQuestionView question(@PathVariable long id) {
		return cs.view(id);
	}

	@PatchMapping("/cs-questions/{id}")
	CsQuestionDto patchQuestion(@PathVariable long id, @Valid @RequestBody CsService.PatchRequest req) {
		return cs.patch(id, req);
	}

	@PostMapping("/cs-questions/{id}/reviews")
	@ResponseStatus(HttpStatus.CREATED)
	CsReviewDto addReview(@PathVariable long id, @Valid @RequestBody CsService.ReviewRequest req) {
		return cs.addReview(id, req);
	}
}
