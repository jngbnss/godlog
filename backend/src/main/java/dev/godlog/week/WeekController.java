package dev.godlog.week;

import java.time.LocalDate;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WeekController {

	private final WeekService service;

	WeekController(WeekService service) {
		this.service = service;
	}

	@GetMapping("/api/weeks/{weekStart}")
	WeekService.WeekView week(@PathVariable LocalDate weekStart) {
		return service.view(weekStart);
	}
}
