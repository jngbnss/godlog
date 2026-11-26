package dev.godlog.today;

import java.time.LocalDate;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
class TodayController {

	private final TodayService service;

	TodayController(TodayService service) {
		this.service = service;
	}

	@GetMapping("/today")
	TodayService.TodayView today(@RequestParam(required = false) LocalDate date) {
		return service.view(date);
	}

	@PutMapping("/check-ins/{date}")
	TodayService.CheckInDto putCheckIn(@PathVariable LocalDate date,
			@Valid @RequestBody TodayService.CheckInRequest req) {
		return service.putCheckIn(date, req);
	}

	@PostMapping("/logs")
	ResponseEntity<LogDto> addLog(@Valid @RequestBody TodayService.LogRequest req) {
		TodayService.SavedLog saved;
		try {
			saved = service.addLog(req);
		}
		catch (DataIntegrityViolationException e) {
			// 같은 clientId 요청 두 개가 동시에 들어와 DB가 두 번째를 막았다. 먼저 저장된 것을 돌려준다.
			saved = service.addLog(req);
		}
		return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK).body(saved.log());
	}

	@PatchMapping("/logs/{id}")
	LogDto patchLog(@PathVariable long id, @Valid @RequestBody TodayService.LogPatchRequest req) {
		return service.patchLog(id, req);
	}

	@DeleteMapping("/logs/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteLog(@PathVariable long id) {
		service.deleteLog(id);
	}
}
