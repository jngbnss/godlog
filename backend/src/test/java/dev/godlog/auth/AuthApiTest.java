package dev.godlog.auth;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import dev.godlog.support.IntegrationTest;

@AutoConfigureMockMvc
class AuthApiTest extends IntegrationTest {

	@Autowired
	MockMvc mvc;

	@Test
	void 로그인_없이_API를_부르면_401이다() throws Exception {
		mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/today")).andExpect(status().isUnauthorized());
	}

	// CSRF 쿠키 발급은 MockMvc에서 보이지 않아 scripts/smoke.sh가 실제 서버로 확인한다.

	@Test
	void 로그인하면_세션으로_API를_쓸_수_있다() throws Exception {
		MockHttpSession session = new MockHttpSession();

		mvc.perform(post("/api/auth/login").session(session).with(csrf()).param("username", "dev")
				.param("password", "dev").param("remember-me", "on")).andExpect(status().isNoContent())
				.andExpect(cookie().exists("remember-me"));

		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("dev"));
	}

	@Test
	void 비밀번호가_틀리면_401이다() throws Exception {
		mvc.perform(post("/api/auth/login").with(csrf()).param("username", "dev").param("password", "wrong"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void CSRF_토큰_없는_쓰기_요청은_거절한다() throws Exception {
		mvc.perform(post("/api/auth/login").param("username", "dev").param("password", "dev"))
				.andExpect(status().isForbidden());
	}
}
