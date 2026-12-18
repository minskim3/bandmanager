package com.bandmanager.auth;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.atomic.AtomicLong;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** 테스트용 카카오 로그인: 스텁한 KakaoClient로 login → callback을 거쳐 로그인 세션을 만든다. */
class KakaoLogin {

	private static final AtomicLong NEXT_KAKAO_ID = new AtomicLong(System.nanoTime());

	static long newKakaoId() {
		return NEXT_KAKAO_ID.incrementAndGet();
	}

	static MockHttpSession login(MockMvc mvc, KakaoClient kakaoClient, long kakaoId, String nickname)
			throws Exception {
		MockHttpSession session = (MockHttpSession) mvc.perform(get("/api/auth/kakao/login").param("returnTo", "/"))
			.andExpect(status().isFound())
			.andReturn()
			.getRequest()
			.getSession();
		String code = "code-" + kakaoId;
		given(kakaoClient.fetchUser(code)).willReturn(new KakaoClient.KakaoUser(kakaoId, nickname));
		mvc.perform(get("/api/auth/kakao/callback").session(session)
			.param("code", code)
			.param("state", (String) session.getAttribute("kakao.state"))).andExpect(status().isFound());
		return session;
	}

}
