package dev.godlog.today;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;

@Entity
public class CheckIn {

	public enum Condition { GOOD, OK, BAD }

	@Id
	LocalDate date;

	@Enumerated(EnumType.STRING)
	Condition condition;

	BigDecimal sleepHours;

	BigDecimal weightKg;

	String memo;

	Instant updatedAt;

	protected CheckIn() {
	}

	CheckIn(LocalDate date) {
		this.date = date;
	}

	public LocalDate getDate() {
		return date;
	}

	public Condition getCondition() {
		return condition;
	}

	public BigDecimal getSleepHours() {
		return sleepHours;
	}

	public BigDecimal getWeightKg() {
		return weightKg;
	}

	public String getMemo() {
		return memo;
	}
}
