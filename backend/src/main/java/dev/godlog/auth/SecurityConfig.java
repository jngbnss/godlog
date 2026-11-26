package dev.godlog.auth;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 사용자 1명짜리 로그인. 세션 쿠키 + remember-me, CSRF는 쿠키(XSRF-TOKEN)로 SPA에 넘긴다.
 * API는 리다이렉트하지 않고 401을 돌려준다.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	private static final int REMEMBER_ME_SECONDS = 60 * 60 * 24 * 30;

	@Bean
	SecurityFilterChain filterChain(HttpSecurity http, UserDetailsService users,
			@Value("${app.auth.remember-me-key}") String rememberMeKey, Environment env) throws Exception {
		if (env.acceptsProfiles(Profiles.of("prod")) && rememberMeKey.length() < 32) {
			throw new IllegalStateException("prod 프로필에서는 REMEMBER_ME_KEY를 32자 이상 임의 문자열로 지정해야 합니다");
		}
		http.authorizeHttpRequests(auth -> auth
				.requestMatchers("/api/auth/login", "/actuator/health").permitAll()
				.requestMatchers("/api/**").authenticated()
				.anyRequest().permitAll()) // 정적 파일과 SPA 경로
				.formLogin(form -> form.loginProcessingUrl("/api/auth/login")
						.successHandler((req, res, auth) -> res.setStatus(HttpStatus.NO_CONTENT.value()))
						.failureHandler((req, res, e) -> res.sendError(HttpStatus.UNAUTHORIZED.value())))
				.logout(logout -> logout.logoutUrl("/api/auth/logout")
						.logoutSuccessHandler((req, res, auth) -> res.setStatus(HttpStatus.NO_CONTENT.value())))
				// 키를 고정해야 재배포해도 로그인이 유지된다.
				.rememberMe(rm -> rm.key(rememberMeKey).userDetailsService(users)
						.tokenValiditySeconds(REMEMBER_ME_SECONDS))
				.exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
				.csrf(csrf -> csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
						.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
				.addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class);
		return http.build();
	}

	@Bean
	UserDetailsService users(@Value("${app.auth.username}") String username,
			@Value("${app.auth.password}") String password, Environment env) {
		boolean encoded = password.startsWith("{");
		if (!encoded && env.acceptsProfiles(Profiles.of("prod"))) {
			throw new IllegalStateException("prod 프로필에서는 APP_PASSWORD를 {bcrypt}... 형식으로 지정해야 합니다");
		}
		return new InMemoryUserDetailsManager(
				User.withUsername(username).password(encoded ? password : "{noop}" + password).roles("USER").build());
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

	/** 토큰을 한 번 읽어야 쿠키가 내려간다. SPA가 첫 요청부터 토큰을 갖게 한다. */
	static class CsrfCookieFilter extends OncePerRequestFilter {

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws ServletException, IOException {
			CsrfToken token = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
			if (token != null) {
				token.getToken();
			}
			chain.doFilter(request, response);
		}
	}
}
