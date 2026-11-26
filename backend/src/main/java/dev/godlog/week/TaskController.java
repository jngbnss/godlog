package dev.godlog.week;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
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

@RestController
@RequestMapping("/api/tasks")
class TaskController {

	record Backlog(List<TaskService.BacklogWeek> weeks) {
	}

	private final TaskService service;

	TaskController(TaskService service) {
		this.service = service;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	TaskDto create(@Valid @RequestBody TaskService.CreateRequest req) {
		return TaskDto.of(service.create(req));
	}

	@PatchMapping("/{id}")
	TaskDto patch(@PathVariable long id, @Valid @RequestBody TaskService.PatchRequest req) {
		return TaskDto.of(service.patch(id, req));
	}

	@PostMapping("/{id}/carry")
	@ResponseStatus(HttpStatus.CREATED)
	TaskDto carry(@PathVariable long id) {
		try {
			return TaskDto.of(service.carry(id));
		}
		catch (DataIntegrityViolationException e) {
			// 두 요청이 동시에 들어와 DB의 UNIQUE 제약이 두 번째를 막은 경우
			throw TaskService.alreadyCarried();
		}
	}

	@PostMapping("/drop")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void drop(@Valid @RequestBody TaskService.DropRequest req) {
		service.drop(req.ids());
	}

	@GetMapping("/backlog")
	Backlog backlog() {
		return new Backlog(service.backlog());
	}

	@GetMapping("/chores")
	List<TaskDto> chores(@RequestParam(defaultValue = "TODO") Task.Status status) {
		return service.chores(status).stream().map(TaskDto::of).toList();
	}
}
