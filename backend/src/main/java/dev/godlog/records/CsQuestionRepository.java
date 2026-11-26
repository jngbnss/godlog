package dev.godlog.records;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CsQuestionRepository extends JpaRepository<CsQuestion, Long> {

	List<CsQuestion> findByFieldOrderByIdAsc(CsQuestion.Field field);

	List<CsQuestion> findTop3ByNextReviewDateLessThanEqualOrderByNextReviewDateAscIdAsc(LocalDate date);
}
