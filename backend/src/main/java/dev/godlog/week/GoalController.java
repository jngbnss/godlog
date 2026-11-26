package dev.godlog.week;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api/goals")
class GoalController {

	record ArchiveRequest(@NotNull Boolean archived) {
	}

	private final GoalService service;

	GoalController(GoalService service) {
		this.service = service;
	}

	@GetMapping
	List<GoalDto> list(@RequestParam(defaultValue = "false") boolean includeArchived) {
		return service.list(includeArchived).stream().map(GoalDto::of).toList();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	GoalDto create(@Valid @RequestBody GoalService.CreateRequest req) {
		return GoalDto.of(service.create(req));
	}

	@PatchMapping("/{id}")
	GoalDto patch(@PathVariable long id, @Valid @RequestBody GoalService.PatchRequest req) {
		return GoalDto.of(service.patch(id, req));
	}

	@PostMapping("/{id}/archive")
	GoalDto archive(@PathVariable long id, @Valid @RequestBody ArchiveRequest req) {
		return GoalDto.of(service.setArchived(id, req.archived()));
	}
}
