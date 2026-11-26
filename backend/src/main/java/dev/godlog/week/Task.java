package dev.godlog.week;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Version;

@Entity
public class Task {

	public enum Kind { PLAN, CHORE }

	public enum Status { TODO, DONE, DROPPED }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	Long goalId;

	String title;

	@Enumerated(EnumType.STRING)
	Kind kind;

	LocalDate weekStart;

	LocalDate date;

	LocalDate dueDate;

	@Enumerated(EnumType.STRING)
	Status status = Status.TODO;

	int sortOrder;

	Long carriedFromId;

	Instant completedAt;

	@Version
	long version;

	protected Task() {
	}

	static Task plan(String title, Long goalId, LocalDate weekStart, LocalDate date) {
		Task t = new Task();
		t.kind = Kind.PLAN;
		t.title = title;
		t.goalId = goalId;
		t.weekStart = weekStart;
		t.date = date;
		return t;
	}

	static Task chore(String title, Long goalId, LocalDate dueDate) {
		Task t = new Task();
		t.kind = Kind.CHORE;
		t.title = title;
		t.goalId = goalId;
		t.dueDate = dueDate;
		return t;
	}

	void markStatus(Status next, Instant now) {
		this.status = next;
		this.completedAt = next == Status.DONE ? now : null;
	}

	public Long getId() {
		return id;
	}

	public Long getGoalId() {
		return goalId;
	}

	public String getTitle() {
		return title;
	}

	public Kind getKind() {
		return kind;
	}

	public LocalDate getWeekStart() {
		return weekStart;
	}

	public LocalDate getDate() {
		return date;
	}

	public LocalDate getDueDate() {
		return dueDate;
	}

	public Status getStatus() {
		return status;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public Long getCarriedFromId() {
		return carriedFromId;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public long getVersion() {
		return version;
	}
}
