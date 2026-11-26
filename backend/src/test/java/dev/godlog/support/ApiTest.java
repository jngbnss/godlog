package dev.godlog.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import com.jayway.jsonpath.JsonPath;

/** 로그인된 사용자로 API를 부르는 테스트 바탕. */
@AutoConfigureMockMvc
public abstract class ApiTest extends IntegrationTest {

	@Autowired
	protected MockMvc mvc;

	protected ResultActions get(String url, Object... vars) throws Exception {
		return mvc.perform(MockMvcRequestBuilders.get(url, vars).with(user("dev")));
	}

	protected ResultActions post(String url, String json, Object... vars) throws Exception {
		return send(MockMvcRequestBuilders.post(url, vars), json);
	}

	protected ResultActions patch(String url, String json, Object... vars) throws Exception {
		return send(MockMvcRequestBuilders.patch(url, vars), json);
	}

	protected ResultActions put(String url, String json, Object... vars) throws Exception {
		return send(MockMvcRequestBuilders.put(url, vars), json);
	}

	protected ResultActions delete(String url, Object... vars) throws Exception {
		return mvc.perform(MockMvcRequestBuilders.delete(url, vars).with(user("dev")).with(csrf()));
	}

	private ResultActions send(MockHttpServletRequestBuilder builder, String json) throws Exception {
		return mvc.perform(builder.with(user("dev")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
				.content(json == null ? "{}" : json));
	}

	protected static long idOf(ResultActions result) throws Exception {
		return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	protected static <T> T read(ResultActions result, String path) throws Exception {
		return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path);
	}
}
