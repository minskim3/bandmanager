package com.bandmanager.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

/** 카카오 로그인 REST API. 받는 정보는 회원번호와 닉네임뿐이다 (FR-20, NFR-15). */
@Component
class KakaoClient {

	static final String AUTHORIZE_URL = "https://kauth.kakao.com/oauth/authorize";

	private static final String TOKEN_URL = "https://kauth.kakao.com/oauth/token";

	private static final String USER_URL = "https://kapi.kakao.com/v2/user/me";

	private static final String UNLINK_URL = "https://kapi.kakao.com/v1/user/unlink";

	/** 앱과 연결되지 않은 사용자 (사용자가 카카오 설정에서 이미 연결을 끊은 경우) */
	private static final int NOT_REGISTERED_USER = -101;

	private final RestClient restClient;

	private final String clientId;

	private final String clientSecret;

	private final String redirectUri;

	private final String adminKey;

	KakaoClient(RestClient.Builder builder, @Value("${kakao.client-id}") String clientId,
			@Value("${kakao.client-secret}") String clientSecret, @Value("${kakao.redirect-uri}") String redirectUri,
			@Value("${kakao.admin-key}") String adminKey) {
		this.restClient = builder.build();
		this.clientId = clientId;
		this.clientSecret = clientSecret;
		this.redirectUri = redirectUri;
		this.adminKey = adminKey;
	}

	String clientId() {
		return clientId;
	}

	String redirectUri() {
		return redirectUri;
	}

	/** 인가 코드로 토큰을 받고, 그 토큰으로 사용자 정보를 받는다. */
	KakaoUser fetchUser(String code) {
		try {
			MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
			form.add("grant_type", "authorization_code");
			form.add("client_id", clientId);
			form.add("redirect_uri", redirectUri);
			form.add("code", code);
			if (!clientSecret.isBlank()) {
				form.add("client_secret", clientSecret);
			}
			TokenResponse token = restClient.post()
				.uri(TOKEN_URL)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve()
				.body(TokenResponse.class);
			if (token == null || token.accessToken() == null) {
				throw loginFailed(null);
			}
			UserResponse user = restClient.get()
				.uri(USER_URL)
				.header("Authorization", "Bearer " + token.accessToken())
				.retrieve()
				.body(UserResponse.class);
			if (user == null || user.id() == null) {
				throw loginFailed(null);
			}
			return new KakaoUser(user.id(), user.nickname());
		}
		catch (RestClientException e) {
			throw loginFailed(e);
		}
	}

	private static ResponseStatusException loginFailed(Exception e) {
		return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 로그인에 실패했어요. 다시 시도해 주세요", e);
	}

	/** 어드민 키로 앱과 카카오 계정의 연결을 끊는다 (FR-23). */
	void unlink(long kakaoId) {
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("target_id_type", "user_id");
		form.add("target_id", Long.toString(kakaoId));
		try {
			restClient.post()
				.uri(UNLINK_URL)
				.header("Authorization", "KakaoAK " + adminKey)
				.contentType(MediaType.APPLICATION_FORM_URLENCODED)
				.body(form)
				.retrieve()
				.toBodilessEntity();
		}
		catch (HttpClientErrorException e) {
			KakaoError error = e.getResponseBodyAs(KakaoError.class);
			if (error != null && error.code() == NOT_REGISTERED_USER) {
				return;
			}
			throw unlinkFailed(e);
		}
		catch (RestClientException e) {
			throw unlinkFailed(e);
		}
	}

	private static ResponseStatusException unlinkFailed(Exception e) {
		return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "카카오 연결을 끊지 못했어요. 잠시 후 다시 시도해 주세요", e);
	}

	record KakaoUser(long id, String nickname) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record TokenResponse(@JsonProperty("access_token") String accessToken) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record UserResponse(Long id, @JsonProperty("kakao_account") KakaoAccount kakaoAccount) {

		/** 닉네임은 동의 항목이라 없을 수 있다 */
		String nickname() {
			return kakaoAccount == null || kakaoAccount.profile() == null ? null : kakaoAccount.profile().nickname();
		}

	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record KakaoAccount(Profile profile) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Profile(String nickname) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record KakaoError(int code) {
	}

}
