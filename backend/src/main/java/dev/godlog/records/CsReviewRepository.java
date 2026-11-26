package dev.godlog.records;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CsReviewRepository extends JpaRepository<CsReview, Long> {

	List<CsReview> findByQuestionIdOrderByDateDescIdDesc(Long questionId);

	boolean existsByQuestionIdAndDateAfter(Long questionId, LocalDate date);
}
