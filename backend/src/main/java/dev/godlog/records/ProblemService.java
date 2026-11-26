package dev.godlog.records;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.godlog.common.ApiException;
import dev.godlog.common.LogicalDate;
import dev.godlog.common.ReviewSchedule;
import dev.godlog.records.RecordsDtos.AttemptDto;
import dev.godlog.records.RecordsDtos.DueProblem;
import dev.godlog.records.RecordsDtos.ProblemDto;
import dev.godlog.records.RecordsDtos.ProblemView;
import dev.godlog.records.RecordsDtos.TagStat;


import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
@Transactional
public class ProblemService {

	static final int MAX_TAG_LENGTH = 30;

	private static final Comparator<Attempt> LATEST_FIRST = Comparator.comparing(Attempt::getDate)
			.thenComparing(Attempt::getId).reversed();

	public record UpsertRequest(@NotNull @Min(1) Integer bojId, @Size(max = 200) String title,
			@Size(max = 20) String level, List<String> tags) {
	}

	public record PatchRequest(@Size(max = 200) String title, @Size(max = 20) String level, List<String> tags) {
	}

	public record AttemptRequest(@NotNull LocalDate date, @Min(1) @Max(600) Integer minutes,
			@NotNull Attempt.Result result, @Size(max = 1000) String memo) {
	}

	public record Upserted(ProblemDto problem, boolean created) {
	}

	private final ProblemRepository problems;
	private final AttemptRepository attempts;
	private final LogicalDate logicalDate;

	ProblemService(ProblemRepository problems, AttemptRepository attempts, LogicalDate logicalDate) {
		this.problems = problems;
		this.attempts = attempts;
		this.logicalDate = logicalDate;
	}

	/** 같은 백준 번호가 이미 있으면 새로 만들지 않고 정보를 합친다. */
	public Upserted upsert(UpsertRequest req) {
		Problem existing = problems.findByBojId(req.bojId()).orElse(null);
		Problem problem = existing != null ? existing : new Problem(req.bojId());
		apply(problem, req.title(), req.level(), req.tags(), false);
		problem = problems.saveAndFlush(problem);
		return new Upserted(ProblemDto.of(problem, latestAttempt(problem.getId())), existing == null);
	}

	public ProblemDto patch(long id, PatchRequest req) {
		Problem problem = problems.findById(id).orElseThrow(ApiException::notFound);
		apply(problem, req.title(), req.level(), req.tags(), true);
		return ProblemDto.of(problems.saveAndFlush(problem), latestAttempt(id));
	}

	private static void apply(Problem problem, String title, String level, List<String> tags, boolean replaceTags) {
		if (title != null && !title.isBlank()) {
			problem.title = title.strip();
		}
		if (level != null && !level.isBlank()) {
			problem.level = level.strip();
		}
		if (tags != null) {
			Set<String> normalized = normalizeTags(tags);
			if (replaceTags) {
				problem.tags.clear();
			}
			problem.tags.addAll(normalized);
		}
	}

	static Set<String> normalizeTags(List<String> tags) {
		Set<String> normalized = new LinkedHashSet<>();
		for (String raw : tags) {
			String tag = raw == null ? "" : raw.strip().toLowerCase();
			if (tag.isEmpty()) {
				continue;
			}
			if (tag.length() > MAX_TAG_LENGTH) {
				throw ApiException.validation("태그는 " + MAX_TAG_LENGTH + "자까지예요");
			}
			normalized.add(tag);
		}
		return normalized;
	}

	public AttemptDto addAttempt(long problemId, AttemptRequest req) {
		Problem problem = problems.findById(problemId).orElseThrow(ApiException::notFound);
		logicalDate.requireNotFuture(req.date());
		Attempt attempt = attempts
				.save(new Attempt(problemId, req.date(), req.minutes(), req.result(), blankToNull(req.memo())));
		// 지난 날짜를 나중에 채워 넣는 경우에는 복습 일정을 건드리지 않는다.
		if (!attempts.existsByProblemIdAndDateAfter(problemId, req.date())) {
			int interval = ReviewSchedule.next(problem.reviewIntervalDays, req.result().outcome);
			problem.reviewIntervalDays = interval;
			problem.nextReviewDate = req.date().plusDays(interval);
		}
		return AttemptDto.of(attempt);
	}

	@Transactional(readOnly = true)
	public List<ProblemDto> list(String tag, boolean dueOnly) {
		LocalDate today = logicalDate.today();
		String wanted = tag == null || tag.isBlank() ? null : tag.strip().toLowerCase();
		List<Problem> found = problems.findAll().stream()
				.filter(p -> wanted == null || p.getTags().contains(wanted))
				.filter(p -> !dueOnly || (p.getNextReviewDate() != null && !p.getNextReviewDate().isAfter(today)))
				.toList();
		Map<Long, Attempt> latest = attempts.findByProblemIdIn(found.stream().map(Problem::getId).toList()).stream()
				.collect(Collectors.toMap(Attempt::getProblemId, a -> a,
						(a, b) -> LATEST_FIRST.compare(a, b) <= 0 ? a : b));
		return found.stream()
				.sorted(Comparator
						.comparing(Problem::getNextReviewDate, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(Problem::getBojId))
				.map(p -> ProblemDto.of(p, latest.get(p.getId()))).toList();
	}

	@Transactional(readOnly = true)
	public ProblemView view(long id) {
		Problem problem = problems.findById(id).orElseThrow(ApiException::notFound);
		List<Attempt> history = attempts.findByProblemIdOrderByDateDescIdDesc(id);
		return new ProblemView(ProblemDto.of(problem, history.isEmpty() ? null : history.get(0)),
				history.stream().map(AttemptDto::of).toList());
	}

	@Transactional(readOnly = true)
	public List<TagStat> tagStats() {
		Map<String, long[]> counts = new TreeMap<>();
		for (Object[] row : problems.countAttemptsByTagAndResult()) {
			long[] byResult = counts.computeIfAbsent((String) row[0], t -> new long[Attempt.Result.values().length]);
			byResult[((Attempt.Result) row[1]).ordinal()] = (Long) row[2];
		}
		return counts.entrySet().stream().map(e -> {
			long[] c = e.getValue();
			return new TagStat(e.getKey(), c[0] + c[1] + c[2] + c[3], c[Attempt.Result.SELF.ordinal()],
					c[Attempt.Result.HINT.ordinal()], c[Attempt.Result.EDITORIAL.ordinal()],
					c[Attempt.Result.FAIL.ordinal()]);
		}).toList();
	}

	@Transactional(readOnly = true)
	public List<DueProblem> due(LocalDate date) {
		return problems.findTop3ByNextReviewDateLessThanEqualOrderByNextReviewDateAscIdAsc(date).stream()
				.map(p -> new DueProblem(p.getId(), p.getBojId(), p.getTitle(), p.getNextReviewDate())).toList();
	}

	private Attempt latestAttempt(Long problemId) {
		return attempts.findByProblemIdOrderByDateDescIdDesc(problemId).stream().findFirst().orElse(null);
	}

	static String blankToNull(String s) {
		return s == null || s.isBlank() ? null : s.strip();
	}
}
