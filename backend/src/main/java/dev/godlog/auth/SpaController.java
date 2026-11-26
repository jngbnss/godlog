package dev.godlog.auth;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 새로고침해도 화면 경로가 열리도록 index.html로 넘긴다. */
@Controller
class SpaController {

	@GetMapping({ "/login", "/week", "/records" })
	String spa() {
		return "forward:/index.html";
	}
}
