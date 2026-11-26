package dev.godlog.today;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.godlog.common.ApiException;
import dev.godlog.common.LogicalDate;
import dev.godlog.records.CsService;
import dev.godlog.records.ProblemService;
import dev.godlog.records.RecordsDtos.DueProblem;
import dev.godlog.records.RecordsDtos.DueQuestion;
import dev.godlog.week.Goal;
import dev.godlog.week.GoalDto;
import dev.godlog.week.GoalRepository;
import dev.godlog.week.GoalService;
import dev.godlog.week.Task;
import dev.godlog.week.TaskDto;
import dev.godlog.week.TaskRepository;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
@Transactional
public class TodayService {

	public record CheckInDto(LocalDate date, CheckIn.Condition condition, BigDecimal sleepHours, BigDecimal weightKg,
			String memo) {

		static CheckInDto of(CheckIn c) {
			return c == null ? null
					: new CheckInDto(c.getDate(), c.getCondition(), c.getSleepHours(), c.getWeightKg(), c.getMemo());
		}
	}

	/** 보낸 값으로 그날 체크인을 통째로 바꾼다. null은 비우기다. */
	public record CheckInRequest(CheckIn.Condition condition,
			@DecimalMin("0") @DecimalMax("24") BigDecimal sleepHours,
			@DecimalMin("20") @DecimalMax("300") BigDecimal weightKg, @Size(max = 500) String memo) {
	}

	public record LogRequest(@NotNull UUID clientId, @NotNull LocalDate date, Long goalId,
			@Size(max = 500) String text, @Min(1) @Max(1440) Integer minutes, @Min(1) @Max(1000) Integer count) {
	}

	public record LogPatchRequest(@Size(max = 500) String text, @Min(1) @Max(1440) Integer minutes,
			@Min(1) @Max(1000) Integer count, Long goalId, Boolean clearGoal) {
	}

	public record SavedLog(LogDto log, boolean created) {
	}

	public record TodayView(LocalDate date, LocalDate logicalToday, LocalDate weekStart, CheckInDto checkIn,
			List<TaskDto> tasks, List<LogDto> logs, List<DueProblem> dueProblems, List<DueQuestion> dueQuestions,
			List<GoalDto> goals) {
	}

	private final CheckInRepository checkIns;
	private final LogRepository logs;
	private final TaskRepository tasks;
	private final GoalRepository goals;
	private final ProblemService problems;
	private final CsService cs;
	private final LogicalDate logicalDate;

	TodayService(CheckInRepository checkIns, LogRepository logs, TaskRepository tasks, GoalRepository goals,
			ProblemService problems, CsService cs, LogicalDate logicalDate) {
		this.checkIns = checkIns;
		this.logs = logs;
		this.tasks = tasks;
		this.goals = goals;
		this.problems = problems;
		this.cs = cs;
		this.logicalDate = logicalDate;
	}

	@Transactional(readOnly = true)
	public TodayView view(LocalDate requested) {
		LocalDate today = logicalDate.today();
		LocalDate date = requested == null ? today : requested;
		logicalDate.requireNotFuture(date);
		LocalDate weekStart = LogicalDate.weekStartOf(date);
		List<Goal> allGoals = goals.findAll();
		return new TodayView(date, today, weekStart, CheckInDto.of(checkIns.findById(date).orElse(null)),
				tasksFor(date, weekStart, allGoals),
				logs.findByDateOrderByIdDesc(date).stream().map(LogDto::of).toList(), problems.due(date),
				cs.due(date), allGoals.stream().filter(g -> !g.isArchived()).sorted(GoalService.ORDER)
						.map(GoalDto::of).toList());
	}

	/**
	 * 그 날짜에 지정된 계획 + 그 주에 날짜 없이 잡힌 계획.
	 * 날짜 없는 계획은 끝냈다면 끝낸 날에만 보인다. 정렬은 목표 등급, 순서, 생성 순.
	 */
	List<TaskDto> tasksFor(LocalDate date, LocalDate weekStart, List<Goal> allGoals) {
		Map<Long, Goal> goalById = allGoals.stream().collect(Collectors.toMap(Goal::getId, Function.identity()));
		Comparator<Task> order = Comparator
				.comparing((Task t) -> t.getGoalId() == null ? null : goalById.get(t.getGoalId()).getTier(),
						Comparator.nullsLast(Comparator.naturalOrder()))
				.thenComparingInt(Task::getSortOrder).thenComparing(Task::getId);
		return tasks.findTodayCandidates(date, weekStart).stream()
				.filter(t -> t.getDate() != null || t.getStatus() == Task.Status.TODO
						|| doneOn(t.getCompletedAt(), date))
				.sorted(order).map(TaskDto::of).toList();
	}

	private static boolean doneOn(Instant completedAt, LocalDate date) {
		return completedAt != null && LogicalDate.of(completedAt).equals(date);
	}

	public CheckInDto putCheckIn(LocalDate date, CheckInRequest req) {
		logicalDate.requireNotFuture(date);
		CheckIn checkIn = checkIns.findById(date).orElseGet(() -> new CheckIn(date));
		checkIn.condition = req.condition();
		checkIn.sleepHours = req.sleepHours();
		checkIn.weightKg = req.weightKg();
		checkIn.memo = req.memo() == null || req.memo().isBlank() ? null : req.memo().strip();
		checkIn.updatedAt = logicalDate.now();
		return CheckInDto.of(checkIns.saveAndFlush(checkIn));
	}

	/** 같은 clientId로 다시 보내면 새로 만들지 않고 처음 저장한 기록을 돌려준다(응답 유실 후 재전송 대비). */
	public SavedLog addLog(LogRequest req) {
		var existing = logs.findByClientId(req.clientId());
		if (existing.isPresent()) {
			return new SavedLog(LogDto.of(existing.get()), false);
		}
		logicalDate.requireNotFuture(req.date());
		Goal goal = req.goalId() == null ? null : goals.findById(req.goalId())
				.orElseThrow(() -> ApiException.validation("없는 목표예요"));
		if (goal != null && goal.isArchived()) {
			throw ApiException.validation("보관한 목표에는 기록할 수 없어요");
		}
		validateValues(goal, req.minutes(), req.count());
		String text = req.text() == null ? "" : req.text().strip();
		return new SavedLog(LogDto.of(logs.saveAndFlush(
				new Log(req.clientId(), req.date(), req.goalId(), text, req.minutes(), req.count()))), true);
	}

	public LogDto patchLog(long id, LogPatchRequest req) {
		Log log = logs.findById(id).orElseThrow(ApiException::notFound);
		if (Boolean.TRUE.equals(req.clearGoal())) {
			log.goalId = null;
		}
		else if (req.goalId() != null) {
			goals.findById(req.goalId()).orElseThrow(() -> ApiException.validation("없는 목표예요"));
			log.goalId = req.goalId();
		}
		if (req.text() != null) {
			log.text = req.text().strip();
		}
		Goal goal = log.goalId == null ? null : goals.findById(log.goalId).orElseThrow();
		// 목표를 바꾸면 단위도 바뀌므로 맞지 않는 값은 비운다.
		Integer minutes = req.minutes() != null ? req.minutes() : log.minutes;
		Integer count = req.count() != null ? req.count() : log.count;
		if (goal != null) {
			if (goal.getMetricType() != Goal.MetricType.MINUTES && req.minutes() == null) {
				minutes = null;
			}
			if (goal.getMetricType() != Goal.MetricType.COUNT && req.count() == null) {
				count = null;
			}
		}
		validateValues(goal, minutes, count);
		log.minutes = minutes;
		log.count = count;
		return LogDto.of(logs.saveAndFlush(log));
	}

	public void deleteLog(long id) {
		if (!logs.existsById(id)) {
			throw ApiException.notFound();
		}
		logs.deleteById(id);
	}

	/** 목표 단위에 맞는 값만 받는다. 목표 없는 기록은 자유. */
	static void validateValues(Goal goal, Integer minutes, Integer count) {
		if (goal == null) {
			return;
		}
		switch (goal.getMetricType()) {
			case MINUTES -> {
				if (minutes == null || count != null) {
					throw metric("이 목표는 시간(분)으로 기록해요");
				}
			}
			case COUNT -> {
				if (count == null || minutes != null) {
					throw metric("이 목표는 개수로 기록해요");
				}
			}
			case DAYS -> {
				if (minutes != null || count != null) {
					throw metric("이 목표는 한 날만 기록하면 돼요(숫자 없이)");
				}
			}
		}
	}

	private static ApiException metric(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION", message);
	}
}
