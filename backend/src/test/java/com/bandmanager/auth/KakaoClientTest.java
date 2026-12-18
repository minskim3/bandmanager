package com.bandmanager.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/** 카카오 API 요청·응답 매핑. 실제 카카오는 부르지 않는다. */
class KakaoClientTest {

	MockRestServiceServer server;

	KakaoClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder();
		server = MockRestServiceServer.bindTo(builder).build();
		client = new KakaoClient(builder, "client-id", "client-secret", "http://localhost:5173/api/auth/kakao/callback",
				"admin-key");
	}

	@Test
	@Tag("FR-20")
	void 인가_코드로_토큰을_받고_회원번호와_닉네임만_꺼낸다() {
		server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
			.andExpect(content().formDataContains(Map.of("grant_type", "authorization_code", "client_id", "client-id",
					"redirect_uri", "http://localhost:5173/api/auth/kakao/callback", "code", "auth-code",
					"client_secret", "client-secret")))
			.andRespond(withSuccess("""
					{"token_type":"bearer","access_token":"access-1","expires_in":21599,
					 "refresh_token":"refresh-1","refresh_token_expires_in":5183999}
					""", MediaType.APPLICATION_JSON));
		server.expect(requestTo("https://kapi.kakao.com/v2/user/me"))
			.andExpect(method(HttpMethod.GET))
			.andExpect(header("Authorization", "Bearer access-1"))
			.andRespond(withSuccess("""
					{"id":123456789,"connected_at":"2026-12-18T00:00:00Z",
					 "properties":{"nickname":"옛닉네임"},
					 "kakao_account":{"profile_nickname_needs_agreement":false,"profile":{"nickname":"민서"}}}
					""", MediaType.APPLICATION_JSON));

		KakaoClient.KakaoUser user = client.fetchUser("auth-code");

		assertThat(user).isEqualTo(new KakaoClient.KakaoUser(123456789L, "민서"));
		server.verify();
	}

	@Test
	@Tag("FR-20")
	void 닉네임_동의를_안_했으면_닉네임은_null() {
		server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
			.andRespond(withSuccess("{\"access_token\":\"access-1\"}", MediaType.APPLICATION_JSON));
		server.expect(requestTo("https://kapi.kakao.com/v2/user/me"))
			.andRespond(withSuccess("{\"id\":1,\"kakao_account\":{}}", MediaType.APPLICATION_JSON));

		assertThat(client.fetchUser("auth-code").nickname()).isNull();
	}

	@Test
	@Tag("FR-20")
	void 토큰_요청이_실패하면_502() {
		server.expect(requestTo("https://kauth.kakao.com/oauth/token"))
			.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
				.body("{\"error\":\"invalid_grant\",\"error_description\":\"authorization code not found\"}"));

		assertThatThrownBy(() -> client.fetchUser("bad-code")).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
	}

	@Test
	@Tag("FR-23")
	void 어드민_키로_회원번호를_지정해_연결을_끊는다() {
		server.expect(requestTo("https://kapi.kakao.com/v1/user/unlink"))
			.andExpect(method(HttpMethod.POST))
			.andExpect(header("Authorization", "KakaoAK admin-key"))
			.andExpect(content().formDataContains(Map.of("target_id_type", "user_id", "target_id", "123456789")))
			.andRespond(withSuccess("{\"id\":123456789}", MediaType.APPLICATION_JSON));

		client.unlink(123456789L);

		server.verify();
	}

	@Test
	@Tag("FR-23")
	void 이미_카카오에서_연결을_끊은_사용자면_성공으로_본다() {
		server.expect(requestTo("https://kapi.kakao.com/v1/user/unlink"))
			.andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
				.body("{\"code\":-101,\"msg\":\"NotRegisteredUserException\"}"));

		assertThatNoException().isThrownBy(() -> client.unlink(1L));
	}

	@Test
	@Tag("FR-23")
	void 연결_끊기가_다른_이유로_실패하면_502() {
		server.expect(requestTo("https://kapi.kakao.com/v1/user/unlink"))
			.andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
				.body("{\"code\":-401,\"msg\":\"InvalidTokenException\"}"));

		assertThatThrownBy(() -> client.unlink(1L)).isInstanceOfSatisfying(ResponseStatusException.class,
				e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
	}

}
