package dev.godlog.today;

import java.time.LocalDate;
import java.util.UUID;

public record LogDto(Long id, UUID clientId, LocalDate date, Long goalId, String text, Integer minutes,
		Integer count) {

	public static LogDto of(Log l) {
		return new LogDto(l.getId(), l.getClientId(), l.getDate(), l.getGoalId(), l.getText(), l.getMinutes(),
				l.getCount());
	}
}
