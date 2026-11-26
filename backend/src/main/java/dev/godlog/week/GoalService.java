package dev.godlog.week;

import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.godlog.common.ApiException;
import dev.godlog.today.LogRepository;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
@Transactional
public class GoalService {

	/** 최우선 먼저, 그다음 사용자가 정한 순서. */
	public static final Comparator<Goal> ORDER = Comparator.comparing(Goal::getTier)
			.thenComparingInt(Goal::getSortOrder).thenComparing(Goal::getId);

	public record CreateRequest(@NotNull Goal.Area area, @NotNull Goal.Tier tier,
			@NotBlank @Size(max = 100) String title, @NotNull Goal.MetricType metricType,
			@Min(1) Integer weeklyTarget) {
	}

	public record PatchRequest(@NotNull Long version, @Size(min = 1, max = 100) String title, Goal.Tier tier,
			@Min(1) Integer weeklyTarget, Boolean clearWeeklyTarget, Integer sortOrder, Goal.MetricType metricType) {
	}

	private final GoalRepository goals;
	private final LogRepository logs;

	GoalService(GoalRepository goals, LogRepository logs) {
		this.goals = goals;
		this.logs = logs;
	}

	@Transactional(readOnly = true)
	public List<Goal> list(boolean includeArchived) {
		return goals.findAll().stream().filter(g -> includeArchived || !g.isArchived()).sorted(ORDER).toList();
	}

	public Goal create(CreateRequest req) {
		Goal goal = new Goal(req.area(), req.tier(), req.title().strip(), req.metricType(), req.weeklyTarget());
		goal.sortOrder = goals.findAll().stream().mapToInt(Goal::getSortOrder).max().orElse(0) + 10;
		return goals.saveAndFlush(goal);
	}

	public Goal patch(long id, PatchRequest req) {
		Goal goal = goals.findById(id).orElseThrow(ApiException::notFound);
		if (goal.getVersion() != req.version()) {
			throw ApiException.versionConflict();
		}
		if (req.metricType() != null && req.metricType() != goal.metricType) {
			// 단위를 바꾸면 이미 쌓인 기록의 합계가 뜻을 잃는다.
			if (logs.existsByGoalId(id)) {
				throw new ApiException(HttpStatus.CONFLICT, "GOAL_METRIC_LOCKED", "기록이 있는 목표는 단위를 바꿀 수 없어요");
			}
			goal.metricType = req.metricType();
		}
		if (req.title() != null) {
			goal.title = req.title().strip();
		}
		if (req.tier() != null) {
			goal.tier = req.tier();
		}
		if (Boolean.TRUE.equals(req.clearWeeklyTarget())) {
			goal.weeklyTarget = null;
		}
		else if (req.weeklyTarget() != null) {
			goal.weeklyTarget = req.weeklyTarget();
		}
		if (req.sortOrder() != null) {
			goal.sortOrder = req.sortOrder();
		}
		return goals.saveAndFlush(goal);
	}

	public Goal setArchived(long id, boolean archived) {
		Goal goal = goals.findById(id).orElseThrow(ApiException::notFound);
		goal.archived = archived;
		return goals.saveAndFlush(goal);
	}
}
