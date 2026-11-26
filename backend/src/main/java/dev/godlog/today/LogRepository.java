package dev.godlog.today;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LogRepository extends JpaRepository<Log, Long> {

	Optional<Log> findByClientId(UUID clientId);

	List<Log> findByDateOrderByIdDesc(LocalDate date);

	List<Log> findByGoalIdNotNullAndDateBetween(LocalDate from, LocalDate to);

	boolean existsByGoalId(Long goalId);
}
