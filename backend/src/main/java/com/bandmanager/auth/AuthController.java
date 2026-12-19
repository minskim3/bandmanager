package com.bandmanager.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/auth")
class AuthController {

	private static final String SESSION_STATE = "kakao.state";

	private static final String SESSION_RETURN_TO = "kakao.returnTo";

	/** 프론트가 로그인에서 돌아왔을 때 계정 연결을 하라는 표시 (frontend api.ts KAKAO_LOGIN_FLAG) */
	private static final String KAKAO_LOGIN_FLAG = "kakaoLogin";

	private final SecureRandom random = new SecureRandom();

	private final AccountService accountService;

	private final KakaoClient kakaoClient;

	AuthController(AccountService accountService, KakaoClient kakaoClient) {
		this.accountService = accountService;
		this.kakaoClient = kakaoClient;
	}

	// FR-20, FR-21: 카카오 로그인으로 보내고, 끝나면 returnTo로 돌아온다
	@GetMapping("/kakao/login")
	ResponseEntity<Void> login(@RequestParam(required = false) String returnTo, HttpSession session) {
		String state = newState();
		session.setAttribute(SESSION_STATE, state);
		session.setAttribute(SESSION_RETURN_TO, safeReturnTo(returnTo));
		URI authorize = UriComponentsBuilder.fromUriString(KakaoClient.AUTHORIZE_URL)
			.queryParam("response_type", "code")
			.queryParam("client_id", kakaoClient.clientId())
			.queryParam("redirect_uri", kakaoClient.redirectUri())
			.queryParam("state", state)
			.encode()
			.build()
			.toUri();
		return redirect(authorize);
	}

	@GetMapping("/kakao/callback")
	ResponseEntity<Void> callback(@RequestParam(required = false) String code,
			@RequestParam(required = false) String state, HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		Object expected = session == null ? null : session.getAttribute(SESSION_STATE);
		// 새로고침·뒤로 가기·두 탭에서 동시 로그인이면 state가 맞지 않는다. JSON 대신 로그인 화면으로 보낸다
		if (state == null || !state.equals(expected)) {
			return redirect(loginFailed(session == null ? null : (String) session.getAttribute(SESSION_RETURN_TO)));
		}
		session.removeAttribute(SESSION_STATE);
		String returnTo = (String) session.getAttribute(SESSION_RETURN_TO);
		session.removeAttribute(SESSION_RETURN_TO);
		// 사용자가 카카오 동의 화면에서 취소하면 code 없이 error와 함께 돌아온다.
		// 세션에 예전 로그인이 남아 있을 수 있으니, 계정 연결 표시를 빼서 연결하지 않게 한다 (FR-22)
		if (code == null) {
			return redirect(URI.create(withoutLoginFlag(returnTo)));
		}
		KakaoClient.KakaoUser user;
		try {
			user = kakaoClient.fetchUser(code);
		}
		catch (ResponseStatusException e) {
			return redirect(loginFailed(returnTo));
		}
		Account account = accountService.findOrCreate(user);
		// 세션 고정 공격 방지: 로그인하면 세션 ID를 바꾼다
		request.changeSessionId();
		session.setAttribute(AccountService.SESSION_ACCOUNT_ID, account.getId());
		return redirect(URI.create(returnTo));
	}

	@GetMapping("/me")
	AccountResponse me(HttpServletRequest request) {
		Account account = accountService.requireLogin(request);
		return new AccountResponse(account.getId(), account.getKakaoNickname());
	}

	// FR-23
	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
	}

	// FR-23: 탈퇴. 카카오 연결을 끊고 계정을 지운다
	@DeleteMapping("/me")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void withdraw(HttpServletRequest request) {
		accountService.withdraw(accountService.requireLogin(request));
		request.getSession().invalidate();
	}

	/** 오픈 리다이렉트 방지: 이 사이트 안의 경로(/로 시작, //·\·제어 문자 없음)만 허용한다. */
	static String safeReturnTo(String returnTo) {
		if (returnTo == null || !returnTo.startsWith("/") || returnTo.startsWith("//")) {
			return "/";
		}
		for (char c : returnTo.toCharArray()) {
			if (c == '\\' || c < 0x20 || c == 0x7f) {
				return "/";
			}
		}
		try {
			URI uri = URI.create(returnTo);
			return uri.getScheme() == null && uri.getRawAuthority() == null ? returnTo : "/";
		}
		catch (IllegalArgumentException e) {
			return "/";
		}
	}

	private static String withoutLoginFlag(String returnTo) {
		return UriComponentsBuilder.fromUriString(returnTo).replaceQueryParam(KAKAO_LOGIN_FLAG).build().toUriString();
	}

	/**
	 * 로그인 화면(frontend LoginPage)에 실패 안내를 띄우고, 다시 로그인하면 returnTo로 돌아가게 한다.
	 * 로그인 화면의 뒤로가기가 예전 로그인으로 계정을 연결하지 않도록 연결 표시는 뺀다 (FR-22)
	 */
	private static URI loginFailed(String returnTo) {
		UriComponentsBuilder login = UriComponentsBuilder.fromPath("/login").queryParam("error", "1");
		if (returnTo == null) {
			return login.build().toUri();
		}
		// returnTo 안의 ?, & 까지 인코딩하려면 변수로 넘겨야 한다
		return login.queryParam("returnTo", "{returnTo}").encode().buildAndExpand(withoutLoginFlag(returnTo)).toUri();
	}

	private String newState() {
		byte[] bytes = new byte[24];
		random.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static ResponseEntity<Void> redirect(URI location) {
		return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
	}

	record AccountResponse(Long accountId, String nickname) {
	}

}
