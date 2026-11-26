package dev.godlog.today;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Log {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	UUID clientId;

	LocalDate date;

	Long goalId;

	String text;

	Integer minutes;

	Integer count;

	protected Log() {
	}

	Log(UUID clientId, LocalDate date, Long goalId, String text, Integer minutes, Integer count) {
		this.clientId = clientId;
		this.date = date;
		this.goalId = goalId;
		this.text = text;
		this.minutes = minutes;
		this.count = count;
	}

	public Long getId() {
		return id;
	}

	public UUID getClientId() {
		return clientId;
	}

	public LocalDate getDate() {
		return date;
	}

	public Long getGoalId() {
		return goalId;
	}

	public String getText() {
		return text;
	}

	public Integer getMinutes() {
		return minutes;
	}

	public Integer getCount() {
		return count;
	}
}
