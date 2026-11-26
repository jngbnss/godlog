package dev.godlog.auth;

import java.security.Principal;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuthController {

	@GetMapping("/api/auth/me")
	Map<String, String> me(Principal principal) {
		return Map.of("username", principal.getName());
	}
}
