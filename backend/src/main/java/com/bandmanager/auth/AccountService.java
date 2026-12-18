package com.bandmanager.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

	static final String SESSION_ACCOUNT_ID = "accountId";

	private final AccountRepository accountRepository;

	private final KakaoClient kakaoClient;

	AccountService(AccountRepository accountRepository, KakaoClient kakaoClient) {
		this.accountRepository = accountRepository;
		this.kakaoClient = kakaoClient;
	}

	@Transactional
	Account findOrCreate(KakaoClient.KakaoUser user) {
		return accountRepository.findByKakaoId(user.id()).map(account -> {
			account.updateNickname(user.nickname());
			return account;
		}).orElseGet(() -> accountRepository.save(new Account(user.id(), user.nickname())));
	}

	/** 로그인 세션의 계정. 세션이 없거나 계정이 지워졌으면 401 (NFR-2). 세션을 새로 만들지 않는다. */
	@Transactional(readOnly = true)
	public Account requireLogin(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		Object accountId = session == null ? null : session.getAttribute(SESSION_ACCOUNT_ID);
		if (!(accountId instanceof Long id)) {
			throw notLoggedIn();
		}
		return accountRepository.findById(id).orElseThrow(AccountService::notLoggedIn);
	}

	/** FR-23: 카카오 연결을 끊고 계정을 지운다. 멤버 연결은 FK(on delete set null)로 함께 풀린다. */
	@Transactional
	void withdraw(Account account) {
		kakaoClient.unlink(account.getKakaoId());
		accountRepository.delete(account);
	}

	private static ResponseStatusException notLoggedIn() {
		return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "카카오 로그인이 필요해요");
	}

}
