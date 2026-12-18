package com.bandmanager.member;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class MemberApiTest {

	@Autowired
	MockMvc mvc;

	@Test
	@Tag("FR-3")
	void 닉네임과_세션으로_입장하면_멤버_토큰을_받는다() throws Exception {
		String code = createBand();

		join(code, "  민서  ")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.memberId").isNumber())
			.andExpect(jsonPath("$.nickname").value("민서"))
			.andExpect(jsonPath("$.token").isNotEmpty());
	}

	@Test
	@Tag("FR-3")
	void 닉네임이_비었거나_12자를_넘으면_400() throws Exception {
		String code = createBand();

		join(code, "  ").andExpect(status().isBadRequest());
		join(code, "\u3000\u3000").andExpect(status().isBadRequest());
		join(code, "가".repeat(13)).andExpect(status().isBadRequest());
		join(code, "가".repeat(12)).andExpect(status().isCreated());
	}

	@Test
	@Tag("FR-3")
	void 세션을_고르지_않았거나_목록에_없는_세션이면_400() throws Exception {
		String code = createBand();

		joinWith(code, "{\"nickname\": \"민서\"}").andExpect(status().isBadRequest());
		joinWith(code, "{\"nickname\": \"민서\", \"session\": \"TRUMPET\"}").andExpect(status().isBadRequest());
	}

	@Test
	@Tag("FR-3")
	void 같은_밴드에서_닉네임이_겹치면_409_다른_밴드면_허용() throws Exception {
		String code = createBand();
		join(code, "민서").andExpect(status().isCreated());

		join(code, "민서").andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("이미 쓰고 있는 닉네임이에요"));
		join(createBand(), "민서").andExpect(status().isCreated());
	}

	@Test
	void 없는_밴드에_입장하면_404() throws Exception {
		join("nope000000", "민서").andExpect(status().isNotFound());
	}

	@Test
	@Tag("FR-4")
	void 저장된_토큰으로_내_멤버를_확인한다() throws Exception {
		String code = createBand();
		String token = token(join(code, "민서"));

		mvc.perform(get("/api/bands/{code}/members/me", code).header("X-Member-Token", token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.nickname").value("민서"));
	}

	@Test
	@Tag("FR-4")
	void 토큰이_없거나_틀리면_401() throws Exception {
		String code = createBand();

		mvc.perform(get("/api/bands/{code}/members/me", code)).andExpect(status().isUnauthorized());
		mvc.perform(get("/api/bands/{code}/members/me", code).header("X-Member-Token", "wrong"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-24")
	void 멤버_목록을_입장한_순서로_보여주고_다른_밴드_멤버는_섞이지_않는다() throws Exception {
		String code = createBand();
		String token = token(join(code, "민서"));
		joinWith(code, "{\"nickname\": \"지우\", \"session\": \"BASS\"}").andExpect(status().isCreated());
		join(createBand(), "다른밴드").andExpect(status().isCreated());

		mvc.perform(get("/api/bands/{code}/members", code).header("X-Member-Token", token))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[*].nickname", contains("민서", "지우")))
			.andExpect(jsonPath("$[*].session", contains("DRUM", "BASS")));
		mvc.perform(get("/api/bands/{code}/members", code)).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("NFR-1")
	void 다른_밴드의_토큰으로는_내_멤버를_확인할_수_없다() throws Exception {
		String bandA = createBand();
		String bandB = createBand();
		String tokenOfA = token(join(bandA, "민서"));

		mvc.perform(get("/api/bands/{code}/members/me", bandB).header("X-Member-Token", tokenOfA))
			.andExpect(status().isUnauthorized());
	}

	private String createBand() throws Exception {
		String body = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.code");
	}

	private ResultActions join(String code, String nickname) throws Exception {
		return joinWith(code, "{\"nickname\": \"" + nickname + "\", \"session\": \"DRUM\"}");
	}

	private ResultActions joinWith(String code, String body) throws Exception {
		return mvc.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private String token(ResultActions joined) throws Exception {
		return JsonPath.read(joined.andReturn().getResponse().getContentAsString(), "$.token");
	}

}
