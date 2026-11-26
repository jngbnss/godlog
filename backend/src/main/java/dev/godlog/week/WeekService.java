package dev.godlog.week;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.godlog.common.LogicalDate;
import dev.godlog.system.BackupStatusReader;
import dev.godlog.today.CheckIn;
import dev.godlog.today.CheckInRepository;
import dev.godlog.today.Log;
import dev.godlog.today.LogRepository;

@Service
@Transactional(readOnly = true)
public class WeekService {

	/** actual이 null이면 "기록 없음"이다. 0과 구분한다. */
	public record Progress(Long goalId, String title, Goal.Area area, Goal.Tier tier, Goal.MetricType metricType,
			Integer weeklyTarget, Integer actual, Double ratio) {
	}

	public record Weight(BigDecimal latest, BigDecimal avg7) {
	}

	public record WeekView(LocalDate weekStart, List<Progress> progress, List<TaskDto> tasks, long backlogCount,
			Weight weight, BackupStatusReader.BackupStatus backup) {
	}

	private final GoalRepository goals;
	private final TaskRepository tasks;
	private final LogRepository logs;
	private final CheckInRepository checkIns;
	private final LogicalDate logicalDate;
	private final BackupStatusReader backupStatus;

	WeekService(GoalRepository goals, TaskRepository tasks, LogRepository logs, CheckInRepository checkIns,
			LogicalDate logicalDate, BackupStatusReader backupStatus) {
		this.goals = goals;
		this.tasks = tasks;
		this.logs = logs;
		this.checkIns = checkIns;
		this.logicalDate = logicalDate;
		this.backupStatus = backupStatus;
	}

	public WeekView view(LocalDate weekStart) {
		TaskService.requireMonday(weekStart);
		List<TaskDto> weekTasks = tasks
				.findByKindAndWeekStartAndStatusNot(Task.Kind.PLAN, weekStart, Task.Status.DROPPED).stream()
				.map(TaskDto::of).toList();
		long backlogCount = tasks.countByKindAndStatusAndWeekStartBefore(Task.Kind.PLAN, Task.Status.TODO,
				logicalDate.thisWeek());
		return new WeekView(weekStart, progress(weekStart), weekTasks, backlogCount, weight(), backupStatus.read());
	}

	List<Progress> progress(LocalDate weekStart) {
		Map<Long, List<Log>> logsByGoal = logs.findByGoalIdNotNullAndDateBetween(weekStart, weekStart.plusDays(6))
				.stream().collect(Collectors.groupingBy(Log::getGoalId));
		return goals.findAll().stream()
				// 보관한 목표라도 그 주에 기록이 있으면 보여준다.
				.filter(g -> !g.isArchived() || logsByGoal.containsKey(g.getId())).sorted(GoalService.ORDER)
				.map(g -> toProgress(g, logsByGoal.get(g.getId()))).toList();
	}

	private static Progress toProgress(Goal goal, List<Log> goalLogs) {
		Integer actual = goalLogs == null ? null : switch (goal.getMetricType()) {
			case MINUTES -> goalLogs.stream().map(Log::getMinutes).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
			case COUNT -> goalLogs.stream().map(Log::getCount).filter(Objects::nonNull).mapToInt(Integer::intValue).sum();
			case DAYS -> (int) goalLogs.stream().map(Log::getDate).distinct().count();
		};
		Double ratio = actual == null || goal.getWeeklyTarget() == null ? null
				: actual / (double) goal.getWeeklyTarget();
		return new Progress(goal.getId(), goal.getTitle(), goal.getArea(), goal.getTier(), goal.getMetricType(),
				goal.getWeeklyTarget(), actual, ratio);
	}

	private Weight weight() {
		LocalDate today = logicalDate.today();
		CheckIn latest = checkIns.findFirstByWeightKgNotNullAndDateLessThanEqualOrderByDateDesc(today);
		List<CheckIn> lastWeek = checkIns.findByWeightKgNotNullAndDateBetweenOrderByDateDesc(today.minusDays(6), today);
		BigDecimal avg7 = lastWeek.isEmpty() ? null
				: lastWeek.stream().map(CheckIn::getWeightKg).reduce(BigDecimal.ZERO, BigDecimal::add)
						.divide(BigDecimal.valueOf(lastWeek.size()), 2, RoundingMode.HALF_UP);
		return new Weight(latest == null ? null : latest.getWeightKg(), avg7);
	}
}
