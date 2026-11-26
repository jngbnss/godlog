package dev.godlog.records;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;

@Entity
public class Problem {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	int bojId;

	String title = "";

	String level;

	Integer reviewIntervalDays;

	LocalDate nextReviewDate;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "problem_tag", joinColumns = @JoinColumn(name = "problem_id"))
	@Column(name = "tag")
	Set<String> tags = new LinkedHashSet<>();

	protected Problem() {
	}

	Problem(int bojId) {
		this.bojId = bojId;
	}

	public Long getId() {
		return id;
	}

	public int getBojId() {
		return bojId;
	}

	public String getTitle() {
		return title;
	}

	public String getLevel() {
		return level;
	}

	public Integer getReviewIntervalDays() {
		return reviewIntervalDays;
	}

	public LocalDate getNextReviewDate() {
		return nextReviewDate;
	}

	public Set<String> getTags() {
		return tags;
	}
}
