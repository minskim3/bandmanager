package com.bandmanager.auth;

import static com.bandmanager.auth.KakaoLogin.login;
import static com.bandmanager.auth.KakaoLogin.newKakaoId;
import static org.hamcrest.Matchers.nullValue;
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
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** FR-22: 로그인한 카카오 계정과 지금 기기의 멤버 연결 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AccountLinkApiTest {

	@Autowired
	MockMvc mvc;

	@MockitoBean
	KakaoClient kakaoClient;

	@Test
	@Tag("FR-22")
	void 이_밴드에_연결된_멤버가_없으면_지금_멤버와_연결한다() throws Exception {
		String code = createBand();
		Joined me = join(code, "민서");
		MockHttpSession session = login(mvc, kakaoClient, newKakaoId(), "민서");

		link(code, me.token(), session).andExpect(status().isOk())
			.andExpect(jsonPath("$.memberId").value(me.memberId()))
			.andExpect(jsonPath("$.nickname").value("민서"))
			.andExpect(jsonPath("$.token").value(nullValue()));
		// 다시 불러도 그대로 (같은 계정과 이미 연결됨)
		link(code, me.token(), session).andExpect(status().isOk())
			.andExpect(jsonPath("$.memberId").value(me.memberId()))
			.andExpect(jsonPath("$.token").value(nullValue()));
	}

	@Test
	@Tag("FR-22")
	void 이_밴드의_다른_멤버와_연결된_계정이면_그_멤버의_새_토큰을_준다() throws Exception {
		String code = createBand();
		long kakaoId = newKakaoId();
		Joined phone = join(code, "민서");
		link(code, phone.token(), login(mvc, kakaoClient, kakaoId, "민서")).andExpect(status().isOk());
		Joined laptop = join(code, "민서노트북");

		String body = link(code, laptop.token(), login(mvc, kakaoClient, kakaoId, "민서")).andExpect(status().isOk())
			.andExpect(jsonPath("$.memberId").value(phone.memberId()))
			.andExpect(jsonPath("$.nickname").value("민서"))
			.andExpect(jsonPath("$.token").isNotEmpty())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String newToken = JsonPath.read(body, "$.token");

		// 새 토큰은 연결된 멤버로 인증되고, 다른 기기의 토큰도 계속 쓸 수 있다
		me(code, newToken).andExpect(jsonPath("$.memberId").value(phone.memberId()));
		me(code, phone.token()).andExpect(jsonPath("$.memberId").value(phone.memberId()));
		// 이 기기에서 쓰던 멤버는 그대로 남는다
		me(code, laptop.token()).andExpect(jsonPath("$.memberId").value(laptop.memberId()));
	}

	@Test
	@Tag("FR-22")
	void 지금_멤버가_다른_카카오_계정과_연결되어_있으면_409() throws Exception {
		String code = createBand();
		Joined me = join(code, "민서");
		link(code, me.token(), login(mvc, kakaoClient, newKakaoId(), "민서")).andExpect(status().isOk());

		link(code, me.token(), login(mvc, kakaoClient, newKakaoId(), "다른사람")).andExpect(status().isConflict())
			.andExpect(jsonPath("$.detail").value("이 멤버는 다른 카카오 계정과 연결되어 있어요"));
	}

	@Test
	@Tag("FR-22")
	@Tag("NFR-1")
	void 한_계정이_여러_밴드에_있으면_밴드마다_따로_연결한다() throws Exception {
		MockHttpSession session = login(mvc, kakaoClient, newKakaoId(), "민서");
		String bandA = createBand();
		String bandB = createBand();
		Joined inA = join(bandA, "민서");
		Joined inB = join(bandB, "민서B");

		link(bandA, inA.token(), session).andExpect(jsonPath("$.memberId").value(inA.memberId()));

		link(bandB, inB.token(), session).andExpect(status().isOk())
			.andExpect(jsonPath("$.memberId").value(inB.memberId()))
			.andExpect(jsonPath("$.token").value(nullValue()));
	}

	@Test
	@Tag("NFR-2")
	void 로그인하지_않았으면_401() throws Exception {
		String code = createBand();
		Joined me = join(code, "민서");

		mvc.perform(post("/api/bands/{code}/members/me/account", code).header("X-Member-Token", me.token()))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.detail").value("카카오 로그인이 필요해요"));
	}

	@Test
	@Tag("NFR-1")
	@Tag("NFR-2")
	void 멤버_토큰이_없거나_다른_밴드의_것이면_401() throws Exception {
		MockHttpSession session = login(mvc, kakaoClient, newKakaoId(), "민서");
		String bandA = createBand();
		String bandB = createBand();
		Joined inA = join(bandA, "민서");

		mvc.perform(post("/api/bands/{code}/members/me/account", bandA).session(session))
			.andExpect(status().isUnauthorized());
		link(bandB, inA.token(), session).andExpect(status().isUnauthorized());
	}

	private ResultActions link(String code, String token, MockHttpSession session) throws Exception {
		return mvc.perform(
				post("/api/bands/{code}/members/me/account", code).session(session).header("X-Member-Token", token));
	}

	private ResultActions me(String code, String token) throws Exception {
		return mvc.perform(get("/api/bands/{code}/members/me", code).header("X-Member-Token", token))
			.andExpect(status().isOk());
	}

	private String createBand() throws Exception {
		String body = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.code");
	}

	private Joined join(String code, String nickname) throws Exception {
		String body = mvc.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON)
			.content("{\"nickname\": \"" + nickname + "\", \"session\": \"DRUM\"}"))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return new Joined(((Number) JsonPath.read(body, "$.memberId")).longValue(), JsonPath.read(body, "$.token"));
	}

	record Joined(long memberId, String token) {
	}

}
