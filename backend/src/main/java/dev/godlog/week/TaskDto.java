package dev.godlog.week;

import java.time.LocalDate;

public record TaskDto(Long id, Long goalId, String title, Task.Kind kind, LocalDate weekStart, LocalDate date,
		LocalDate dueDate, Task.Status status, int sortOrder, Long carriedFromId, long version) {

	public static TaskDto of(Task t) {
		return new TaskDto(t.getId(), t.getGoalId(), t.getTitle(), t.getKind(), t.getWeekStart(), t.getDate(),
				t.getDueDate(), t.getStatus(), t.getSortOrder(), t.getCarriedFromId(), t.getVersion());
	}
}
