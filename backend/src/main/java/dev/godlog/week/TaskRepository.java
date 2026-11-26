package dev.godlog.week;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TaskRepository extends JpaRepository<Task, Long> {

	/** 오늘 화면 후보: 그 날짜에 지정됐거나, 그 주에 날짜 없이 잡힌 계획. */
	@Query("""
			select t from Task t
			where t.kind = dev.godlog.week.Task.Kind.PLAN
			  and t.status <> dev.godlog.week.Task.Status.DROPPED
			  and (t.date = :date or (t.date is null and t.weekStart = :weekStart))
			""")
	List<Task> findTodayCandidates(@Param("date") LocalDate date, @Param("weekStart") LocalDate weekStart);

	List<Task> findByKindAndWeekStartAndStatusNot(Task.Kind kind, LocalDate weekStart, Task.Status status);

	List<Task> findByKindAndStatusAndWeekStartBeforeOrderByWeekStartDescIdAsc(Task.Kind kind, Task.Status status,
			LocalDate weekStart);

	long countByKindAndStatusAndWeekStartBefore(Task.Kind kind, Task.Status status, LocalDate weekStart);

	List<Task> findByKindAndStatus(Task.Kind kind, Task.Status status);

	boolean existsByCarriedFromId(Long carriedFromId);
}
