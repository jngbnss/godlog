package dev.godlog.records;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class CsQuestion {

	public enum Field { NETWORK, DATABASE, OS, JAVA, SPRING, ETC }

	public enum Importance { S, A, B }

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@Enumerated(EnumType.STRING)
	Field field;

	/** 생성할 때만 정한다. 바꿀 수 없으므로 순환이 생기지 않는다. */
	Long parentId;

	String question;

	@Enumerated(EnumType.STRING)
	Importance importance;

	int understanding = 1;

	Integer reviewIntervalDays;

	LocalDate nextReviewDate;

	String note;

	protected CsQuestion() {
	}

	CsQuestion(Field field, Long parentId, String question, Importance importance, int understanding) {
		this.field = field;
		this.parentId = parentId;
		this.question = question;
		this.importance = importance;
		this.understanding = understanding;
	}

	public Long getId() {
		return id;
	}

	public Field getField() {
		return field;
	}

	public Long getParentId() {
		return parentId;
	}

	public String getQuestion() {
		return question;
	}

	public Importance getImportance() {
		return importance;
	}

	public int getUnderstanding() {
		return understanding;
	}

	public Integer getReviewIntervalDays() {
		return reviewIntervalDays;
	}

	public LocalDate getNextReviewDate() {
		return nextReviewDate;
	}

	public String getNote() {
		return note;
	}
}
