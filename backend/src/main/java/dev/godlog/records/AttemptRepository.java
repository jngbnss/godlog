package dev.godlog.records;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AttemptRepository extends JpaRepository<Attempt, Long> {

	List<Attempt> findByProblemIdOrderByDateDescIdDesc(Long problemId);

	List<Attempt> findByProblemIdIn(Collection<Long> problemIds);

	boolean existsByProblemIdAndDateAfter(Long problemId, LocalDate date);
}
