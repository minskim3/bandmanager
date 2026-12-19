package com.bandmanager.auth;

import static com.bandmanager.auth.KakaoLogin.login;
import static com.bandmanager.auth.KakaoLogin.newKakaoId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bandmanager.TestcontainersConfiguration;
import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiTest {

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcTemplate jdbc;

	@MockitoBean
	KakaoClient kakaoClient;

	@Test
	@Tag("FR-20")
	void 로그인하면_state를_세션에_두고_카카오_인가_화면으로_보낸다() throws Exception {
		given(kakaoClient.clientId()).willReturn("client-id");
		given(kakaoClient.redirectUri()).willReturn("http://localhost:5173/api/auth/kakao/callback");

		var result = mvc.perform(get("/api/auth/kakao/login").param("returnTo", "/b/abc?linked=1"))
			.andExpect(status().isFound())
			.andReturn();

		URI location = URI.create(result.getResponse().getRedirectedUrl());
		var params = UriComponentsBuilder.fromUri(location).build().getQueryParams();
		String state = (String) result.getRequest().getSession().getAttribute("kakao.state");
		assertThat(location.getScheme() + "://" + location.getHost() + location.getPath())
			.isEqualTo("https://kauth.kakao.com/oauth/authorize");
		assertThat(params.getFirst("response_type")).isEqualTo("code");
		assertThat(params.getFirst("client_id")).isEqualTo("client-id");
		assertThat(params.getFirst("redirect_uri")).isEqualTo("http://localhost:5173/api/auth/kakao/callback");
		assertThat(state).isNotBlank();
		assertThat(params.getFirst("state")).isEqualTo(state);
	}

	@Test
	@Tag("FR-20")
	@Tag("FR-21")
	void 로그인이_끝나면_계정을_만들고_returnTo로_돌아온다() throws Exception {
		long kakaoId = newKakaoId();
		given(kakaoClient.fetchUser("auth-code")).willReturn(new KakaoClient.KakaoUser(kakaoId, "민서"));
		MockHttpSession session = startLogin("/b/abc?linked=1");

		mvc.perform(get("/api/auth/kakao/callback").session(session)
			.param("code", "auth-code")
			.param("state", state(session))).andExpect(status().isFound()).andExpect(redirectedUrl("/b/abc?linked=1"));

		mvc.perform(get("/api/auth/me").session(session))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.accountId").isNumber())
			.andExpect(jsonPath("$.nickname").value("민서"));
	}

	@Test
	@Tag("FR-20")
	void 같은_카카오_계정으로_다시_로그인하면_같은_계정이고_닉네임은_최신으로() throws Exception {
		long kakaoId = newKakaoId();
		Number first = accountId(login(mvc, kakaoClient, kakaoId, "민서"));
		MockHttpSession again = login(mvc, kakaoClient, kakaoId, "민서2");

		assertThat(accountId(again)).isEqualTo(first);
		mvc.perform(get("/api/auth/me").session(again)).andExpect(jsonPath("$.nickname").value("민서2"));
	}

	@Test
	@Tag("FR-20")
	void state가_다르거나_없으면_계정_연결_표시를_빼고_로그인_화면으로_보낸다() throws Exception {
		// 로그인 화면에서 뒤로 가도 세션에 남은 예전 로그인으로 계정을 연결하지 않아야 한다 (FR-22)
		MockHttpSession session = startLogin("/b/abc?upload=audio&kakaoLogin=1");
		String expected = "/login?error=1&returnTo=%2Fb%2Fabc%3Fupload%3Daudio";

		mvc.perform(get("/api/auth/kakao/callback").session(session).param("code", "c").param("state", "wrong"))
			.andExpect(status().isFound())
			.andExpect(redirectedUrl(expected));
		mvc.perform(get("/api/auth/kakao/callback").session(session).param("code", "c"))
			.andExpect(redirectedUrl(expected));
	}

	@Test
	@Tag("FR-20")
	void 세션이_없으면_돌아올_곳_없이_로그인_화면으로_보낸다() throws Exception {
		mvc.perform(get("/api/auth/kakao/callback").param("code", "c").param("state", "s"))
			.andExpect(status().isFound())
			.andExpect(redirectedUrl("/login?error=1"));
	}

	@Test
	@Tag("FR-20")
	void state는_한_번만_쓸_수_있다() throws Exception {
		given(kakaoClient.fetchUser("auth-code")).willReturn(new KakaoClient.KakaoUser(newKakaoId(), "민서"));
		MockHttpSession session = startLogin("/");
		String state = state(session);
		mvc.perform(get("/api/auth/kakao/callback").session(session).param("code", "auth-code").param("state", state))
			.andExpect(status().isFound());

		mvc.perform(get("/api/auth/kakao/callback").session(session).param("code", "auth-code").param("state", state))
			.andExpect(redirectedUrl("/login?error=1"));
	}

	@Test
	@Tag("FR-21")
	void 카카오_동의_화면에서_취소하면_로그인하지_않고_returnTo로_돌아온다() throws Exception {
		MockHttpSession session = startLogin("/b/abc");

		mvc.perform(get("/api/auth/kakao/callback").session(session)
			.param("error", "access_denied")
			.param("state", state(session))).andExpect(status().isFound()).andExpect(redirectedUrl("/b/abc"));
		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-22")
	void 카카오_동의_화면에서_취소하면_계정_연결_표시를_빼고_돌아온다() throws Exception {
		// 세션에 예전 로그인이 남아 있어도, 취소했으면 화면이 계정 연결을 시도하지 않아야 한다
		MockHttpSession session = startLogin("/b/abc?kakaoLogin=1&tab=songs");

		mvc.perform(get("/api/auth/kakao/callback").session(session)
			.param("error", "access_denied")
			.param("state", state(session))).andExpect(status().isFound()).andExpect(redirectedUrl("/b/abc?tab=songs"));
	}

	@Test
	@Tag("FR-20")
	void 카카오_로그인이_실패하면_로그인_화면으로_보내고_로그인되지_않는다() throws Exception {
		given(kakaoClient.fetchUser("auth-code"))
			.willThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 로그인에 실패했어요. 다시 시도해 주세요"));
		MockHttpSession session = startLogin("/b/abc?kakaoLogin=1");

		mvc.perform(get("/api/auth/kakao/callback").session(session).param("code", "auth-code")
			.param("state", state(session))).andExpect(redirectedUrl("/login?error=1&returnTo=%2Fb%2Fabc"));
		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-21")
	void returnTo가_사이트_밖이면_루트로_돌아온다() throws Exception {
		given(kakaoClient.fetchUser("auth-code")).willReturn(new KakaoClient.KakaoUser(newKakaoId(), "민서"));
		MockHttpSession session = startLogin("https://evil.example");

		mvc.perform(get("/api/auth/kakao/callback").session(session).param("code", "auth-code")
			.param("state", state(session))).andExpect(redirectedUrl("/"));
	}

	@Test
	@Tag("FR-21")
	void returnTo는_사이트_안의_경로만_허용한다() {
		assertThat(AuthController.safeReturnTo("/b/abc?linked=1")).isEqualTo("/b/abc?linked=1");
		assertThat(AuthController.safeReturnTo("/")).isEqualTo("/");
		for (String unsafe : new String[] { null, "", "b/abc", "//evil.example", "/\\evil.example",
				"/\t/evil.example", "https://evil.example", "javascript:alert(1)", "/b/%zz" }) {
			assertThat(AuthController.safeReturnTo(unsafe)).as(String.valueOf(unsafe)).isEqualTo("/");
		}
	}

	@Test
	@Tag("FR-20")
	void 로그인하지_않았으면_내_계정은_401() throws Exception {
		mvc.perform(get("/api/auth/me"))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.detail").value("카카오 로그인이 필요해요"));
	}

	@Test
	@Tag("FR-23")
	void 로그아웃하면_세션이_끝난다() throws Exception {
		MockHttpSession session = login(mvc, kakaoClient, newKakaoId(), "민서");

		mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isNoContent());

		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
	}

	@Test
	@Tag("FR-23")
	void 탈퇴하면_카카오_연결을_끊고_계정과_멤버_연결을_지운다() throws Exception {
		long kakaoId = newKakaoId();
		MockHttpSession session = login(mvc, kakaoClient, kakaoId, "민서");
		Number accountId = accountId(session);
		String code = createBand();
		String token = join(code, "민서");
		mvc.perform(post("/api/bands/{code}/members/me/account", code).session(session).header("X-Member-Token", token))
			.andExpect(status().isOk());

		mvc.perform(delete("/api/auth/me").session(session)).andExpect(status().isNoContent());

		then(kakaoClient).should().unlink(kakaoId);
		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
		assertThat(jdbc.queryForObject("select count(*) from account where id = ?", Integer.class,
				accountId.longValue())).isZero();
		assertThat(jdbc.queryForObject("select count(*) from member where account_id = ?", Integer.class,
				accountId.longValue())).isZero();
		// 멤버와 기기 토큰은 그대로 남는다
		mvc.perform(get("/api/bands/{code}/members/me", code).header("X-Member-Token", token))
			.andExpect(status().isOk());
	}

	@Test
	@Tag("FR-23")
	void 카카오_연결_끊기가_실패하면_계정을_지우지_않는다() throws Exception {
		long kakaoId = newKakaoId();
		MockHttpSession session = login(mvc, kakaoClient, kakaoId, "민서");
		willThrow(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 연결을 끊지 못했어요. 잠시 후 다시 시도해 주세요"))
			.given(kakaoClient).unlink(kakaoId);

		mvc.perform(delete("/api/auth/me").session(session)).andExpect(status().isBadGateway());

		mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
	}

	@Test
	@Tag("FR-23")
	void 로그인하지_않았으면_탈퇴는_401() throws Exception {
		mvc.perform(delete("/api/auth/me")).andExpect(status().isUnauthorized());
	}

	private MockHttpSession startLogin(String returnTo) throws Exception {
		return (MockHttpSession) mvc.perform(get("/api/auth/kakao/login").param("returnTo", returnTo))
			.andExpect(status().isFound())
			.andReturn()
			.getRequest()
			.getSession();
	}

	private static String state(MockHttpSession session) {
		return (String) session.getAttribute("kakao.state");
	}

	private Number accountId(MockHttpSession session) throws Exception {
		return JsonPath.read(mvc.perform(get("/api/auth/me").session(session))
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.accountId");
	}

	private String createBand() throws Exception {
		String body = mvc.perform(post("/api/bands").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "주말밴드"}
				""")).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.code");
	}

	private String join(String code, String nickname) throws Exception {
		String body = mvc.perform(post("/api/bands/{code}/members", code).contentType(MediaType.APPLICATION_JSON)
			.content("{\"nickname\": \"" + nickname + "\", \"session\": \"DRUM\"}")).andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.token");
	}

}
