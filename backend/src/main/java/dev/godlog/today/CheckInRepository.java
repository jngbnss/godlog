package dev.godlog.today;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CheckInRepository extends JpaRepository<CheckIn, LocalDate> {

	/** 체중이 기록된 날만, 최신순. */
	List<CheckIn> findByWeightKgNotNullAndDateBetweenOrderByDateDesc(LocalDate from, LocalDate to);

	CheckIn findFirstByWeightKgNotNullAndDateLessThanEqualOrderByDateDesc(LocalDate date);
}
