package dev.godlog.week;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.godlog.common.ApiException;
import dev.godlog.common.LogicalDate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
@Transactional
public class TaskService {

	public record CreateRequest(@NotNull Task.Kind kind, @NotBlank @Size(max = 200) String title, Long goalId,
			LocalDate weekStart, LocalDate date, LocalDate dueDate) {
	}

	public record PatchRequest(@NotNull Long version, @Size(min = 1, max = 200) String title, Long goalId,
			LocalDate date, Boolean clearDate, LocalDate dueDate, Boolean clearDueDate, Task.Status status,
			Integer sortOrder) {
	}

	public record DropRequest(@NotEmpty List<Long> ids) {
	}

	public record BacklogWeek(LocalDate weekStart, List<TaskDto> tasks) {
	}

	private final TaskRepository tasks;
	private final GoalRepository goals;
	private final LogicalDate logicalDate;

	TaskService(TaskRepository tasks, GoalRepository goals, LogicalDate logicalDate) {
		this.tasks = tasks;
		this.goals = goals;
		this.logicalDate = logicalDate;
	}

	public Task create(CreateRequest req) {
		requireGoal(req.goalId());
		String title = req.title().strip();
		if (req.kind() == Task.Kind.CHORE) {
			return tasks.saveAndFlush(Task.chore(title, req.goalId(), req.dueDate()));
		}
		if (req.dueDate() != null) {
			throw ApiException.validation("마감일은 잡무에만 둘 수 있어요");
		}
		LocalDate weekStart;
		if (req.date() != null) {
			weekStart = LogicalDate.weekStartOf(req.date()); // 날짜가 있으면 주는 서버가 정한다
		}
		else if (req.weekStart() != null) {
			weekStart = requireMonday(req.weekStart());
		}
		else {
			weekStart = logicalDate.thisWeek();
		}
		return tasks.saveAndFlush(Task.plan(title, req.goalId(), weekStart, req.date()));
	}

	public Task patch(long id, PatchRequest req) {
		Task task = tasks.findById(id).orElseThrow(ApiException::notFound);
		if (task.status == Task.Status.DROPPED) {
			throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "버린 할 일은 바꿀 수 없어요");
		}
		if (task.getVersion() != req.version()) {
			throw ApiException.versionConflict();
		}
		if (req.title() != null) {
			task.title = req.title().strip();
		}
		if (req.goalId() != null) {
			requireGoal(req.goalId());
			task.goalId = req.goalId();
		}
		if (req.sortOrder() != null) {
			task.sortOrder = req.sortOrder();
		}
		if (task.kind == Task.Kind.PLAN) {
			if (req.dueDate() != null) {
				throw ApiException.validation("마감일은 잡무에만 둘 수 있어요");
			}
			if (Boolean.TRUE.equals(req.clearDate())) {
				task.date = null;
			}
			else if (req.date() != null) {
				task.date = req.date();
				task.weekStart = LogicalDate.weekStartOf(req.date());
			}
		}
		else if (Boolean.TRUE.equals(req.clearDueDate())) {
			task.dueDate = null;
		}
		else if (req.dueDate() != null) {
			task.dueDate = req.dueDate();
		}
		if (req.status() != null && req.status() != task.status) {
			task.markStatus(req.status(), logicalDate.now());
		}
		return tasks.saveAndFlush(task);
	}

	/**
	 * 지난 주의 미완료 계획을 이번 주로 옮긴다. 원본은 DROPPED로 남기고 새 Task를 만든다.
	 * carried_from_id가 UNIQUE라서 동시에 두 번 눌러도 하나만 생긴다.
	 */
	public Task carry(long id) {
		Task original = tasks.findById(id).orElseThrow(ApiException::notFound);
		if (original.kind != Task.Kind.PLAN) {
			throw ApiException.validation("잡무는 이월하지 않아요");
		}
		if (tasks.existsByCarriedFromId(id)) {
			throw alreadyCarried();
		}
		if (original.status != Task.Status.TODO) {
			throw new ApiException(HttpStatus.CONFLICT, "INVALID_TRANSITION", "미완료 할 일만 이월할 수 있어요");
		}
		Task carried = Task.plan(original.title, original.goalId, logicalDate.thisWeek(), null);
		carried.carriedFromId = original.id;
		carried.sortOrder = original.sortOrder;
		original.markStatus(Task.Status.DROPPED, logicalDate.now());
		return tasks.saveAndFlush(carried);
	}

	static ApiException alreadyCarried() {
		return new ApiException(HttpStatus.CONFLICT, "ALREADY_CARRIED", "이미 이월한 할 일이에요");
	}

	public void drop(List<Long> ids) {
		for (Task task : tasks.findAllById(ids)) {
			if (task.status == Task.Status.TODO) {
				task.markStatus(Task.Status.DROPPED, logicalDate.now());
			}
		}
	}

	@Transactional(readOnly = true)
	public List<BacklogWeek> backlog() {
		Map<LocalDate, List<TaskDto>> byWeek = new LinkedHashMap<>();
		for (Task task : tasks.findByKindAndStatusAndWeekStartBeforeOrderByWeekStartDescIdAsc(Task.Kind.PLAN,
				Task.Status.TODO, logicalDate.thisWeek())) {
			byWeek.computeIfAbsent(task.weekStart, w -> new java.util.ArrayList<>()).add(TaskDto.of(task));
		}
		return byWeek.entrySet().stream().map(e -> new BacklogWeek(e.getKey(), e.getValue())).toList();
	}

	@Transactional(readOnly = true)
	public List<Task> chores(Task.Status status) {
		return tasks.findByKindAndStatus(Task.Kind.CHORE, status).stream()
				.sorted(Comparator.comparing(Task::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
						.thenComparing(Task::getId))
				.toList();
	}

	static LocalDate requireMonday(LocalDate weekStart) {
		if (!weekStart.equals(LogicalDate.weekStartOf(weekStart))) {
			throw new ApiException(HttpStatus.BAD_REQUEST, "NOT_MONDAY", "주 시작일은 월요일이어야 해요");
		}
		return weekStart;
	}

	private void requireGoal(Long goalId) {
		if (goalId != null && !goals.existsById(goalId)) {
			throw ApiException.validation("없는 목표예요");
		}
	}
}
