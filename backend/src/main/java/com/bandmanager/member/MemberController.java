package com.bandmanager.member;

import com.bandmanager.auth.Account;
import com.bandmanager.auth.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bands/{code}/members")
class MemberController {

	static final String TOKEN_HEADER = "X-Member-Token";

	private final MemberService memberService;

	private final AccountService accountService;

	MemberController(MemberService memberService, AccountService accountService) {
		this.memberService = memberService;
		this.accountService = accountService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	JoinResponse join(@PathVariable String code, @Valid @RequestBody JoinRequest request) {
		MemberService.Joined joined = memberService.join(code, request.nickname(), request.session());
		return new JoinResponse(joined.member().getId(), joined.member().getNickname(), joined.token());
	}

	// FR-24
	@GetMapping
	List<MemberResponse> list(@PathVariable String code,
			@RequestHeader(name = TOKEN_HEADER, required = false) String token) {
		return memberService.members(code, token)
			.stream()
			.map(member -> new MemberResponse(member.getId(), member.getNickname(), member.getSession()))
			.toList();
	}

	@GetMapping("/me")
	MemberResponse me(@PathVariable String code, @RequestHeader(name = TOKEN_HEADER, required = false) String token) {
		Member member = memberService.authenticate(code, token);
		return new MemberResponse(member.getId(), member.getNickname(), member.getSession());
	}

	// FR-22: 멤버 토큰 + 카카오 로그인 세션이 둘 다 있어야 한다
	@PostMapping("/me/account")
	LinkResponse linkAccount(@PathVariable String code,
			@RequestHeader(name = TOKEN_HEADER, required = false) String token, HttpServletRequest request) {
		Account account = accountService.requireLogin(request);
		MemberService.Joined linked = memberService.linkAccount(code, token, account.getId());
		return new LinkResponse(linked.member().getId(), linked.member().getNickname(), linked.token());
	}

	record JoinRequest(@NotBlank @Size(max = 12) String nickname, @NotNull Session session) {
	}

	record JoinResponse(Long memberId, String nickname, String token) {
	}

	/** token: 이 기기가 다른 멤버로 바뀌었을 때만 값이 있다. 프론트는 저장된 토큰을 이것으로 바꾼다 (FR-22.2). */
	record LinkResponse(Long memberId, String nickname, String token) {
	}

	/** session: FR-3 이전에 들어온 멤버는 null */
	record MemberResponse(Long memberId, String nickname, Session session) {
	}

}
