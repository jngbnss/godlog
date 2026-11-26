package dev.godlog.records;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ProblemRepository extends JpaRepository<Problem, Long> {

	Optional<Problem> findByBojId(int bojId);

	List<Problem> findTop3ByNextReviewDateLessThanEqualOrderByNextReviewDateAscIdAsc(LocalDate date);

	/** 태그별 시도 결과 수: [tag, result, count] */
	@Query("""
			select t, a.result, count(a)
			from Problem p join p.tags t join Attempt a on a.problemId = p.id
			group by t, a.result
			""")
	List<Object[]> countAttemptsByTagAndResult();
}
